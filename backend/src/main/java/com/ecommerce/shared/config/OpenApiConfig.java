package com.ecommerce.shared.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI description served at {@code /v3/api-docs} and rendered at
 * {@code /swagger-ui.html}. Both are disabled in the {@code prod} profile.
 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

	@Bean
	OpenAPI ecommerceOpenApi() {
		return new OpenAPI().info(new Info().title("E-commerce API")
			.version("v1")
			.description("Products, users and orders. Errors follow RFC 9457 (application/problem+json)."));
	}

}
