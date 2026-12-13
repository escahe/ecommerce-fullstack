package com.ecommerce;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** The profiles Docker Compose runs with: production settings plus the demo data. */
@IntegrationTest
@ActiveProfiles({ "prod", "docker" })
class DockerProfileIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void demoUsersAndCatalogAreLoaded() {
		assertThat(jdbc.queryForObject("select count(*) from users where email in "
				+ "('admin@ecommerce.local', 'customer@ecommerce.local')", Long.class))
			.isEqualTo(2);
		assertThat(jdbc.queryForObject("select count(*) from products", Long.class)).isPositive();
	}

	@Test
	void apiExplorerStaysAvailableForTheDemo() throws Exception {
		mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
	}

	@Test
	void readinessProbeAnswersForTheContainerHealthCheck() throws Exception {
		mockMvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
	}

}
