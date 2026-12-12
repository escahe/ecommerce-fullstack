package com.ecommerce;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.actuate.endpoint.web.PathMappedEndpoints;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@IntegrationTest
class ApplicationIntegrationTest {

	private static final String UUID_PATTERN = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private PathMappedEndpoints actuatorEndpoints;

	@Test
	void healthIsUpWithoutAuthenticationAndWithoutDetails() throws Exception {
		mockMvc.perform(get("/actuator/health"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("UP"))
			.andExpect(jsonPath("$.components").doesNotExist());
	}

	@Test
	void livenessAndReadinessProbesAreAvailable() throws Exception {
		mockMvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
		mockMvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
	}

	@Test
	void actuatorExposesOnlyHealth() {
		assertThat(actuatorEndpoints.getAllPaths()).containsExactly("/actuator/health");
	}

	@Test
	void anyOtherPathRequiresAuthenticationAndAnswersWithProblemDetail() throws Exception {
		MvcResult result = mockMvc.perform(get("/api/anything"))
			.andExpect(status().isUnauthorized())
			.andExpect(header().string("WWW-Authenticate", "Bearer"))
			.andExpect(header().string("Content-Type", MediaType.APPLICATION_PROBLEM_JSON_VALUE))
			.andExpect(jsonPath("$.status").value(401))
			.andExpect(jsonPath("$.instance").value("/api/anything"))
			.andExpect(jsonPath("$.traceId").isNotEmpty())
			.andReturn();

		String traceId = JsonPath.read(result.getResponse().getContentAsString(), "$.traceId");
		assertThat(result.getResponse().getHeader("X-Request-Id")).isEqualTo(traceId);
	}

	@Test
	void responsesCarrySecurityHeaders() throws Exception {
		mockMvc.perform(get("/actuator/health"))
			.andExpect(header().string("X-Content-Type-Options", "nosniff"))
			.andExpect(header().string("X-Frame-Options", "DENY"))
			.andExpect(header().string("Cache-Control", containsString("no-store")));
	}

	@Test
	void validIncomingRequestIdIsKeptAndInvalidOneIsReplaced() throws Exception {
		mockMvc.perform(get("/actuator/health").header("X-Request-Id", "client-abc_123"))
			.andExpect(header().string("X-Request-Id", "client-abc_123"));

		mockMvc.perform(get("/actuator/health").header("X-Request-Id", "fake entry\tlevel=ERROR"))
			.andExpect(header().string("X-Request-Id", matchesPattern(UUID_PATTERN)));
	}

	@Test
	void openApiDescriptionIsPublishedOutsideProd() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.info.title").value("E-commerce API"));
	}

	@Test
	void databaseSessionsHaveStatementAndLockTimeouts() {
		assertThat(jdbcTemplate.queryForObject("SHOW statement_timeout", String.class)).isEqualTo("5s");
		assertThat(jdbcTemplate.queryForObject("SHOW lock_timeout", String.class)).isEqualTo("2s");
	}

}
