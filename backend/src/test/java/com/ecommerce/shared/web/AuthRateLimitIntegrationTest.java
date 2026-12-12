package com.ecommerce.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ecommerce.IntegrationTest;
import com.ecommerce.TestClients;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class AuthRateLimitIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private RateLimitProperties properties;

	@Test
	void loginIsLimitedPerClientIp(CapturedOutput output) throws Exception {
		RequestPostProcessor attacker = TestClients.newClientIp();
		for (int i = 0; i < properties.capacity(); i++) {
			mockMvc.perform(badLogin().with(attacker)).andExpect(status().isUnauthorized());
		}

		mockMvc.perform(badLogin().with(attacker))
			.andExpect(status().isTooManyRequests())
			.andExpect(header().exists(HttpHeaders.RETRY_AFTER))
			.andExpect(jsonPath("$.detail").value("Too many requests. Try again later."))
			.andExpect(jsonPath("$.traceId").isNotEmpty());

		// Another client is not affected.
		mockMvc.perform(badLogin().with(TestClients.newClientIp())).andExpect(status().isUnauthorized());
		assertThat(output).contains("Security event: rate limit exceeded on /api/auth/login");
	}

	@Test
	void registrationSharesTheLimit() throws Exception {
		RequestPostProcessor client = TestClients.newClientIp();
		for (int i = 0; i < properties.capacity(); i++) {
			mockMvc.perform(invalidRegistration().with(client)).andExpect(status().isBadRequest());
		}

		mockMvc.perform(invalidRegistration().with(client)).andExpect(status().isTooManyRequests());
	}

	@Test
	void retryAfterIsWithinTheRefillPeriod() throws Exception {
		RequestPostProcessor client = TestClients.newClientIp();
		for (int i = 0; i < properties.capacity(); i++) {
			mockMvc.perform(badLogin().with(client));
		}

		String retryAfter = mockMvc.perform(badLogin().with(client))
			.andReturn()
			.getResponse()
			.getHeader(HttpHeaders.RETRY_AFTER);

		assertThat(Long.parseLong(retryAfter)).isBetween(1L, properties.period().toSeconds());
	}

	private static MockHttpServletRequestBuilder badLogin() {
		return post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
			.content("{\"email\":\"nobody@example.com\",\"password\":\"Wrong123!\"}");
	}

	private static MockHttpServletRequestBuilder invalidRegistration() {
		return post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("{}");
	}

}
