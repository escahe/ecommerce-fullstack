package com.ecommerce.identity.adapter.out.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import com.ecommerce.TestJwt;
import com.ecommerce.identity.application.port.out.TokenIssuer.IssuedToken;
import com.ecommerce.identity.domain.Customer;
import com.ecommerce.shared.security.JwtConfig;
import com.nimbusds.jwt.SignedJWT;

import org.junit.jupiter.api.Test;

import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.util.ReflectionTestUtils;

class JwtTokenIssuerTest {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
		.withUserConfiguration(JwtConfig.class, JwtTokenIssuer.class)
		.withPropertyValues(TestJwt.SECRET_PROPERTY, "app.security.jwt.issuer=" + TestJwt.ISSUER,
				"app.security.jwt.audience=" + TestJwt.AUDIENCE, "app.security.jwt.expiry=15m",
				"app.security.jwt.key-id=hs512-1");

	@Test
	void issuesAnHs512TokenThatTheDecoderAccepts() {
		runner.withBean(Clock.class, Clock::systemUTC).run(context -> {
			Customer user = customer(7L);
			IssuedToken token = context.getBean(JwtTokenIssuer.class).issue(user);

			SignedJWT parsed = SignedJWT.parse(token.value());
			assertThat(parsed.getHeader().getAlgorithm().getName()).isEqualTo("HS512");
			assertThat(parsed.getHeader().getKeyID()).isEqualTo("hs512-1");
			assertThat(parsed.getHeader().getType().getType()).isEqualTo("JWT");

			Jwt jwt = context.getBean(JwtDecoder.class).decode(token.value());
			assertThat(jwt.getSubject()).isEqualTo(user.getPublicId().toString()).isNotEqualTo("7");
			assertThat(jwt.getClaimAsString("role")).isEqualTo("CUSTOMER");
			assertThat(jwt.getClaimAsString("email")).isEqualTo("jane@example.com");
			assertThat(jwt.getClaimAsString("iss")).isEqualTo(TestJwt.ISSUER);
			assertThat(jwt.getAudience()).containsExactly(TestJwt.AUDIENCE);
			assertThat(jwt.getId()).isNotBlank();
			assertThat(ChronoUnit.SECONDS.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(900);
			assertThat(token.lifetime().toMinutes()).isEqualTo(15);
		});
	}

	@Test
	void expiryFollowsTheClock() {
		Instant fixed = Instant.parse("2030-01-01T00:00:00Z");
		runner.withBean(Clock.class, () -> Clock.fixed(fixed, ZoneOffset.UTC)).run(context -> {
			IssuedToken token = context.getBean(JwtTokenIssuer.class).issue(customer(7L));

			assertThat(SignedJWT.parse(token.value()).getJWTClaimsSet().getExpirationTime().toInstant())
				.isEqualTo(fixed.plusSeconds(900));
		});
	}

	private static Customer customer(long id) {
		Customer customer = new Customer("jane@example.com", "hash", "Jane");
		ReflectionTestUtils.setField(customer, "id", id);
		return customer;
	}

}
