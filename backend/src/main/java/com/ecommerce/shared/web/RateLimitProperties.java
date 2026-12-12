package com.ecommerce.shared.web;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Limit on the authentication endpoints, per client IP.
 *
 * @param capacity requests allowed in one {@code period}
 * @param period time in which {@code capacity} requests are refilled
 * @param maxClients number of client IPs tracked at once; the least recently seen
 *        are dropped first, so memory stays bounded under a flood of addresses
 */
@ConfigurationProperties("app.security.rate-limit.auth")
public record RateLimitProperties(int capacity, Duration period, long maxClients) {

	public RateLimitProperties {
		if (capacity < 1) {
			throw new IllegalArgumentException("app.security.rate-limit.auth.capacity must be at least 1");
		}
		if (period == null || period.isNegative() || period.isZero()) {
			throw new IllegalArgumentException("app.security.rate-limit.auth.period must be a positive duration");
		}
		if (maxClients < 1) {
			throw new IllegalArgumentException("app.security.rate-limit.auth.max-clients must be at least 1");
		}
	}

}
