package com.ecommerce.shared.web;

import java.io.IOException;
import java.util.Set;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Token-bucket rate limit on login and registration, per client IP, against
 * credential stuffing and password guessing. It runs before Spring Security, so a
 * rejected request costs no password hashing.
 *
 * <p>The client IP is {@code request.getRemoteAddr()}. Behind the nginx proxy it is
 * the forwarded address, because Tomcat trusts {@code X-Forwarded-For} only from
 * internal proxy addresses ({@code server.forward-headers-strategy=native}).
 *
 * <p>The buckets live in this instance's memory: with several instances each one
 * limits separately. A shared store (Redis with Bucket4j) is the next step.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class AuthRateLimitFilter extends OncePerRequestFilter {

	static final Set<String> LIMITED_PATHS = Set.of("/api/auth/login", "/api/auth/register");

	private static final Logger log = LoggerFactory.getLogger(AuthRateLimitFilter.class);

	private final RateLimitProperties properties;

	private final HandlerExceptionResolver exceptionResolver;

	private final Cache<String, Bucket> buckets;

	public AuthRateLimitFilter(RateLimitProperties properties,
			@Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) {
		this.properties = properties;
		this.exceptionResolver = exceptionResolver;
		this.buckets = Caffeine.newBuilder()
			.maximumSize(properties.maxClients())
			.expireAfterAccess(properties.period().multipliedBy(2))
			.build();
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !HttpMethod.POST.matches(request.getMethod()) || !LIMITED_PATHS.contains(request.getRequestURI());
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String client = request.getRemoteAddr();
		ConsumptionProbe probe = buckets.get(client, key -> newBucket()).tryConsumeAndReturnRemaining(1);
		if (probe.isConsumed()) {
			chain.doFilter(request, response);
			return;
		}
		long retryAfter = Math.max(1, Math.ceilDiv(probe.getNanosToWaitForRefill(), 1_000_000_000L));
		log.warn("Security event: rate limit exceeded on {} from {}", request.getRequestURI(), client);
		exceptionResolver.resolveException(request, response, null, new RateLimitExceededException(retryAfter));
	}

	private Bucket newBucket() {
		return Bucket.builder()
			.addLimit(limit -> limit.capacity(properties.capacity())
				.refillIntervally(properties.capacity(), properties.period()))
			.build();
	}

}
