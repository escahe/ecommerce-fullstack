package com.ecommerce.shared.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.ecommerce.IntegrationTest;
import com.ecommerce.TestJwt;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

/** Security headers on every response, and the CORS allow-list. */
@IntegrationTest
class HttpSecurityIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void everyResponseCarriesTheSecurityHeaders() throws Exception {
		mockMvc.perform(get("/actuator/health"))
			.andExpect(status().isOk())
			.andExpect(header().string("Content-Security-Policy", SecurityConfig.CONTENT_SECURITY_POLICY))
			.andExpect(header().string("Referrer-Policy", "no-referrer"))
			.andExpect(header().string("X-Content-Type-Options", "nosniff"))
			.andExpect(header().string("X-Frame-Options", "DENY"))
			.andExpect(header().string(HttpHeaders.CACHE_CONTROL, org.hamcrest.Matchers.containsString("no-store")));
	}

	@Test
	void theContentSecurityPolicyForbidsFramingPluginsAndInlineScripts() {
		org.assertj.core.api.Assertions.assertThat(SecurityConfig.CONTENT_SECURITY_POLICY)
			.contains("frame-ancestors 'none'", "object-src 'none'", "script-src 'self'")
			.doesNotContain("unsafe-eval")
			.doesNotContain("script-src 'self' 'unsafe-inline'");
	}

	@Test
	void anAllowedOriginPassesThePreflight() throws Exception {
		mockMvc.perform(options("/api/auth/login").header(HttpHeaders.ORIGIN, IntegrationTest.ALLOWED_ORIGIN)
			.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
			.header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type"))
			.andExpect(status().isOk())
			.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, IntegrationTest.ALLOWED_ORIGIN))
			.andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));
	}

	@Test
	void anUnknownOriginIsRejected() throws Exception {
		mockMvc.perform(options("/api/auth/login").header(HttpHeaders.ORIGIN, "https://evil.example.com")
			.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
			.andExpect(status().isForbidden())
			.andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
	}

	@Test
	void anUnknownOriginGetsNoCorsHeadersEvenWithAValidToken() throws Exception {
		mockMvc.perform(get("/api/auth/me").header(HttpHeaders.ORIGIN, "https://evil.example.com")
			.header(HttpHeaders.AUTHORIZATION, "Bearer " + TestJwt.customer(UUID.randomUUID())))
			.andExpect(status().isForbidden())
			.andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
	}

}
