package com.ecommerce;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
@ActiveProfiles("prod")
class ProdProfileIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void apiExplorerIsDisabled() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.detail").value("The requested resource was not found."));
		mockMvc.perform(get("/swagger-ui.html")).andExpect(status().isNotFound());
	}

	@Test
	void healthStillAnswers() throws Exception {
		mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
	}

}
