package com.ecommerce.identity.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.ecommerce.IntegrationTest;
import com.ecommerce.TestClients;
import com.ecommerce.TestJwt;
import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jwt.SignedJWT;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class AuthIntegrationTest {

	private static final String PASSWORD = "Secret123!";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void registerCreatesACustomerAndReturnsAToken() throws Exception {
		String email = uniqueEmail();

		register("""
				{"email":"%s","password":"%s","fullName":"  Jane Doe  "}""".formatted(email.toUpperCase(), PASSWORD))
			.andExpect(status().isCreated())
			.andExpect(header().string(HttpHeaders.LOCATION, "/api/auth/me"))
			.andExpect(jsonPath("$.tokenType").value("Bearer"))
			.andExpect(jsonPath("$.expiresIn").value(900))
			.andExpect(jsonPath("$.accessToken").isNotEmpty())
			.andExpect(jsonPath("$.user.email").value(email))
			.andExpect(jsonPath("$.user.fullName").value("Jane Doe"))
			.andExpect(jsonPath("$.user.role").value("CUSTOMER"))
			.andExpect(jsonPath("$.user.passwordHash").doesNotExist());

		assertThat(jdbc.queryForObject("select password_hash from users where email = ?", String.class, email))
			.startsWith("$2a$12$")
			.doesNotContain(PASSWORD);
	}

	@Test
	void registerRejectsAnEmailInUseWhateverItsCase() throws Exception {
		String email = uniqueEmail();
		registerUser(email);

		register(registerBody(email.toUpperCase())).andExpect(status().isConflict())
			.andExpect(jsonPath("$.detail").value("An account with this email already exists."));
	}

	@Test
	void registerListsEveryInvalidField() throws Exception {
		register("""
				{"email":"not-an-email","password":"short","fullName":" "}""")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(org.hamcrest.Matchers.contains("email", "fullName",
					"password")))
			.andExpect(content().string(not(containsString("short"))));
	}

	@Test
	void registerCannotChooseTheRole() throws Exception {
		register("""
				{"email":"%s","password":"%s","fullName":"Mallory","role":"ADMIN"}""".formatted(uniqueEmail(),
				PASSWORD))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("role"))
			.andExpect(jsonPath("$.errors[0].message").value("Unknown field."));
	}

	@Test
	void registerRejectsAPasswordBCryptWouldTruncate() throws Exception {
		register(("""
				{"email":"%s","password":"%s","fullName":"Jane"}""").formatted(uniqueEmail(), "é".repeat(40)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("password"));
	}

	@Test
	void loginReturnsATokenThatOpensMe() throws Exception {
		String email = uniqueEmail();
		registerUser(email);

		String token = accessToken(login(email, PASSWORD).andExpect(status().isOk()));

		mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.email").value(email))
			.andExpect(jsonPath("$.role").value("CUSTOMER"))
			.andExpect(jsonPath("$.id").doesNotExist())
			.andExpect(jsonPath("$.publicId").doesNotExist());
	}

	@Test
	void theTokenIdentifiesTheUserByPublicIdAndResponsesCarryNoId() throws Exception {
		String email = uniqueEmail();
		ResultActions registered = register(registerBody(email)).andExpect(status().isCreated())
			.andExpect(jsonPath("$.user.id").doesNotExist())
			.andExpect(jsonPath("$.user.publicId").doesNotExist());

		String subject = SignedJWT.parse(accessToken(registered)).getJWTClaimsSet().getSubject();

		assertThat(subject).isEqualTo(jdbc.queryForObject("select public_id::text from users where email = ?",
				String.class, email));
		assertThat(subject).isNotEqualTo(
				jdbc.queryForObject("select id::text from users where email = ?", String.class, email));
	}

	@Test
	void theDemoAdminCanLogInWithTheDocumentedPasswordShape() throws Exception {
		String email = uniqueEmail();
		jdbc.update("""
				insert into users (role, email, password_hash, full_name, created_at, updated_at)
				values ('ADMIN', ?, '$2a$12$nr53pNjLpLr7nmThdJND6u57Qkpm3TvnLwlfPeQt9cAoquwWl8i1W', 'Admin', now(), now())
				""", email);

		login(email, "Admin123!demo").andExpect(status().isOk()).andExpect(jsonPath("$.user.role").value("ADMIN"));
	}

	@Test
	void wrongPasswordAndUnknownEmailGetTheSameAnswer() throws Exception {
		String email = uniqueEmail();
		registerUser(email);

		String wrongPassword = login(email, "Wrong123!").andExpect(status().isUnauthorized())
			.andReturn()
			.getResponse()
			.getContentAsString();
		String unknownEmail = login(uniqueEmail(), PASSWORD).andExpect(status().isUnauthorized())
			.andReturn()
			.getResponse()
			.getContentAsString();

		assertThat(JsonPath.<String>read(wrongPassword, "$.detail")).isEqualTo("Invalid email or password.");
		assertThat(JsonPath.<String>read(unknownEmail, "$.detail")).isEqualTo("Invalid email or password.");
	}

	@Test
	void loginValidatesItsInput() throws Exception {
		login("not-an-email", "").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(org.hamcrest.Matchers.contains("email", "password")));
	}

	@Test
	void meRequiresAToken() throws Exception {
		mockMvc.perform(get("/api/auth/me"))
			.andExpect(status().isUnauthorized())
			.andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"));
	}

	@Test
	void meForAUserThatNoLongerExistsIs404() throws Exception {
		mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION,
				"Bearer " + TestJwt.customer(UUID.randomUUID())))
			.andExpect(status().isNotFound());
	}

	@Test
	void passwordsAndTokensNeverReachTheLogs(CapturedOutput output) throws Exception {
		String email = uniqueEmail();
		String token = accessToken(register(registerBody(email)).andExpect(status().isCreated()));
		login(email, "Wrong123!").andExpect(status().isUnauthorized());
		login(email, PASSWORD).andExpect(status().isOk());
		mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token + "x"))
			.andExpect(status().isUnauthorized());

		assertThat(output).contains("Security event: login failed for " + email.charAt(0) + "***@example.com")
			.contains("Security event: authentication failed on GET /api/auth/me")
			.doesNotContain(PASSWORD)
			.doesNotContain("Wrong123!")
			.doesNotContain(token)
			.doesNotContain(email);
	}

	private ResultActions register(String body) throws Exception {
		return mockMvc.perform(post("/api/auth/register").with(TestClients.newClientIp())
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}

	private ResultActions login(String email, String password) throws Exception {
		return mockMvc.perform(post("/api/auth/login").with(TestClients.newClientIp())
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"email":"%s","password":"%s"}""".formatted(email, password)));
	}

	private void registerUser(String email) throws Exception {
		register(registerBody(email)).andExpect(status().isCreated());
	}

	private static String registerBody(String email) {
		return """
				{"email":"%s","password":"%s","fullName":"Jane"}""".formatted(email, PASSWORD);
	}

	private static String accessToken(ResultActions result) throws Exception {
		return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.accessToken");
	}

	private static String uniqueEmail() {
		return "user-" + UUID.randomUUID() + "@example.com";
	}

}
