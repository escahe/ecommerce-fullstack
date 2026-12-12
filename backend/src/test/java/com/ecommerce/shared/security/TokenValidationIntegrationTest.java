package com.ecommerce.shared.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import java.util.stream.Stream;

import com.ecommerce.IntegrationTest;
import com.ecommerce.TestJwt;
import com.nimbusds.jose.JWSAlgorithm;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Every token the resource server must refuse, on a protected endpoint. */
@IntegrationTest
class TokenValidationIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	static Stream<Arguments> rejectedTokens() {
		UUID user = UUID.randomUUID();
		String valid = TestJwt.customer(user);
		String[] parts = valid.split("\\.");
		String tamperedPayload = Base64.getUrlEncoder()
			.withoutPadding()
			.encodeToString(("{\"sub\":\"" + user + "\",\"role\":\"ADMIN\",\"iss\":\"" + TestJwt.ISSUER + "\",\"aud\":\""
					+ TestJwt.AUDIENCE + "\",\"exp\":4102444800}")
				.getBytes());
		byte[] otherKey = new byte[64];
		otherKey[0] = 1;
		return Stream.of(Arguments.of("expired", TestJwt.token(user, "CUSTOMER").expiresAt(Instant.now().minusSeconds(120)).sign()),
				Arguments.of("payload changed after signing", parts[0] + "." + tamperedPayload + "." + parts[2]),
				Arguments.of("signed with another key", TestJwt.token(user, "CUSTOMER").key(otherKey).sign()),
				Arguments.of("HS256 instead of HS512", TestJwt.token(user, "CUSTOMER").algorithm(JWSAlgorithm.HS256).sign()),
				Arguments.of("HS384 instead of HS512", TestJwt.token(user, "CUSTOMER").algorithm(JWSAlgorithm.HS384).sign()),
				Arguments.of("unsigned (alg none)", TestJwt.token(user, "CUSTOMER").unsigned()),
				Arguments.of("another issuer", TestJwt.token(user, "CUSTOMER").issuer("https://evil.example.com").sign()),
				Arguments.of("another audience", TestJwt.token(user, "CUSTOMER").audience("another-app").sign()),
				Arguments.of("numeric subject instead of a public id", TestJwt.token(user, "CUSTOMER").subject("1").sign()),
				Arguments.of("non-canonical UUID subject", TestJwt.token(user, "CUSTOMER").subject("1-1-1-1-1").sign()),
				Arguments.of("not a JWT", "not-a-token"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("rejectedTokens")
	void rejectsTheToken(String reason, String token) throws Exception {
		mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
			.andExpect(status().isUnauthorized())
			.andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PROBLEM_JSON_VALUE))
			.andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
			.andExpect(jsonPath("$.detail").value("Authentication is required to access this resource."))
			.andExpect(jsonPath("$.traceId").isNotEmpty());
	}

	@Test
	void acceptsAValidToken() throws Exception {
		UUID publicId = jdbc.queryForObject("""
				insert into users (role, email, password_hash, full_name, created_at, updated_at)
				values ('CUSTOMER', ?, 'hash', 'Token Test', now(), now()) returning public_id
				""", UUID.class, "token-" + System.nanoTime() + "@example.com");

		mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + TestJwt.customer(publicId)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.fullName").value("Token Test"));
	}

}
