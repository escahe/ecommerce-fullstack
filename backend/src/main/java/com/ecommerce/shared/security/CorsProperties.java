package com.ecommerce.shared.security;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Origins allowed to call the API from a browser. Empty by default: the frontend is
 * served from the same origin (Vite proxy in dev, nginx in Docker), so no
 * cross-origin access is needed unless an origin is listed explicitly.
 */
@ConfigurationProperties("app.security.cors")
public record CorsProperties(List<String> allowedOrigins) {

	public CorsProperties {
		allowedOrigins = allowedOrigins == null ? List.of()
				: allowedOrigins.stream().map(String::strip).filter(origin -> !origin.isEmpty()).toList();
	}

}
