package com.ecommerce.shared.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI description served at {@code /v3/api-docs} and rendered at
 * {@code /swagger-ui.html}. Both are disabled in the {@code prod} profile.
 * Every operation requires a bearer token unless it declares otherwise.
 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

	public static final String BEARER_SCHEME = "bearerAuth";

	@Bean
	OpenAPI ecommerceOpenApi() {
		return new OpenAPI()
			.info(new Info().title("E-commerce API")
				.version("v1")
				.description("Products, users and orders. Errors follow RFC 9457 (application/problem+json). "
						+ "Log in with POST /api/auth/login and use the access token with \"Authorize\"."))
			.components(new Components().addSecuritySchemes(BEARER_SCHEME,
					new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
			.addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME));
	}

}
