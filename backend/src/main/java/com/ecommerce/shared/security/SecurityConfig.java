package com.ecommerce.shared.security;

import java.time.Duration;
import java.util.List;

import com.ecommerce.shared.web.RateLimitProperties;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * HTTP security: stateless bearer-token (JWT) authentication, deny by default,
 * roles from the token, a CORS allow-list, security headers, and 401/403 rendered
 * as {@code ProblemDetail} by the global exception handler.
 *
 * <p>CSRF protection is disabled on purpose: the API does not use cookies or
 * sessions, and a request is authenticated only by a bearer token that a browser
 * never attaches automatically, so a cross-site request cannot ride on the user's
 * credentials.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
@EnableConfigurationProperties({ CorsProperties.class, RateLimitProperties.class })
@Import(JwtConfig.class)
public class SecurityConfig {

	/** Endpoints reachable without authentication. Everything else requires it. */
	static final String[] PUBLIC_PATHS = { "/actuator/health", "/actuator/health/**", "/v3/api-docs",
			"/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**", "/error" };

	/** Public POST endpoints (rate-limited by {@code AuthRateLimitFilter}). */
	static final String[] PUBLIC_POST_PATHS = { "/api/auth/register", "/api/auth/login" };

	/** The public catalog: anyone can browse products and categories. */
	static final String[] PUBLIC_GET_PATHS = { "/api/products", "/api/products/*", "/api/categories" };

	/** Catalog writes: administrators only, checked before the request body is read. */
	static final String[] ADMIN_PATHS = { "/api/products", "/api/products/**" };

	/** Orders: customers only (an admin has no orders). */
	static final String[] CUSTOMER_PATHS = { "/api/orders", "/api/orders/**" };

	/**
	 * The API returns JSON only; the policy also covers the Swagger UI served by this
	 * application. The frontend gets its own policy from nginx.
	 */
	static final String CONTENT_SECURITY_POLICY = "default-src 'self'; script-src 'self'; "
			+ "style-src 'self' 'unsafe-inline'; img-src 'self' data:; object-src 'none'; base-uri 'self'; "
			+ "form-action 'self'; frame-ancestors 'none'";

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http,
			@Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) throws Exception {
		AuthenticationEntryPoint entryPoint = (request, response, ex) -> exceptionResolver.resolveException(request,
				response, null, ex);
		AccessDeniedHandler accessDeniedHandler = (request, response, ex) -> exceptionResolver
			.resolveException(request, response, null, ex);

		http.csrf(AbstractHttpConfigurer::disable)
			.httpBasic(AbstractHttpConfigurer::disable)
			.formLogin(AbstractHttpConfigurer::disable)
			.logout(AbstractHttpConfigurer::disable)
			.cors(Customizer.withDefaults())
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY))
				.referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER)))
			.authorizeHttpRequests(auth -> auth.requestMatchers(PUBLIC_PATHS)
				.permitAll()
				.requestMatchers(HttpMethod.POST, PUBLIC_POST_PATHS)
				.permitAll()
				.requestMatchers(HttpMethod.GET, PUBLIC_GET_PATHS)
				.permitAll()
				.requestMatchers(ADMIN_PATHS)
				.hasRole("ADMIN")
				.requestMatchers(CUSTOMER_PATHS)
				.hasRole("CUSTOMER")
				.anyRequest()
				.authenticated())
			.oauth2ResourceServer(resourceServer -> resourceServer
				.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
				.authenticationEntryPoint(entryPoint)
				.accessDeniedHandler(accessDeniedHandler))
			.exceptionHandling(errors -> errors.authenticationEntryPoint(entryPoint)
				.accessDeniedHandler(accessDeniedHandler));
		return http.build();
	}

	/** Strict allow-list: an origin that is not configured gets no CORS headers and a 403. */
	@Bean
	CorsConfigurationSource corsConfigurationSource(CorsProperties properties) {
		CorsConfiguration cors = new CorsConfiguration();
		cors.setAllowedOrigins(properties.allowedOrigins());
		cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
		cors.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE, "Idempotency-Key",
				"X-Request-Id"));
		cors.setExposedHeaders(
				List.of("X-Request-Id", HttpHeaders.RETRY_AFTER, HttpHeaders.LOCATION, "Idempotent-Replayed"));
		cors.setAllowCredentials(false);
		cors.setMaxAge(Duration.ofHours(1));
		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/api/**", cors);
		return source;
	}

	/** The {@code role} claim becomes the {@code ROLE_CUSTOMER} or {@code ROLE_ADMIN} authority. */
	private static JwtAuthenticationConverter jwtAuthenticationConverter() {
		JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
		authorities.setAuthoritiesClaimName(JwtConfig.ROLE_CLAIM);
		authorities.setAuthorityPrefix("ROLE_");
		JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
		converter.setJwtGrantedAuthoritiesConverter(authorities);
		return converter;
	}

}
