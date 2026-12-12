package com.ecommerce.shared.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Base64;

import com.ecommerce.TestJwt;

import org.junit.jupiter.api.Test;

import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.oauth2.jwt.JwtDecoder;

/**
 * The application refuses to start without a strong key. The same binding runs in
 * every profile, prod included, because no profile provides a default except dev.
 */
class JwtConfigTest {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
		.withUserConfiguration(JwtConfig.class)
		.withPropertyValues("app.security.jwt.issuer=ecommerce-backend", "app.security.jwt.audience=ecommerce-frontend",
				"app.security.jwt.expiry=15m", "app.security.jwt.key-id=hs512-1");

	@Test
	void startsWithA512BitSecret() {
		runner.withPropertyValues(TestJwt.SECRET_PROPERTY)
			.run(context -> assertThat(context).hasNotFailed().hasSingleBean(JwtDecoder.class));
	}

	@Test
	void refusesToStartWithoutASecret() {
		runner.run(context -> assertThat(context).hasFailed()
			.getFailure()
			.rootCause()
			.hasMessageContaining("JWT_SECRET) is required"));
	}

	@Test
	void refusesToStartWithASecretUnder512Bits() {
		String key256 = Base64.getEncoder().encodeToString(new byte[32]);
		runner.withPropertyValues("app.security.jwt.secret=" + key256)
			.run(context -> assertThat(context).hasFailed()
				.getFailure()
				.rootCause()
				.hasMessageContaining("at least 64 bytes (512 bits)")
				.message()
				.doesNotContain(key256));
	}

	@Test
	void refusesToStartWithASecretThatIsNotBase64() {
		runner.withPropertyValues("app.security.jwt.secret=not base64 at all!")
			.run(context -> assertThat(context).hasFailed()
				.getFailure()
				.rootCause()
				.hasMessageContaining("must be Base64-encoded"));
	}

	@Test
	void refusesToStartWithANonPositiveExpiry() {
		runner.withPropertyValues(TestJwt.SECRET_PROPERTY, "app.security.jwt.expiry=0s")
			.run(context -> assertThat(context).hasFailed());
	}

	@Test
	void neverPrintsTheSecret() {
		JwtProperties properties = new JwtProperties(TestJwt.SECRET, "iss", "aud", java.time.Duration.ofMinutes(15),
				"kid");

		assertThat(properties.toString()).doesNotContain(TestJwt.SECRET).contains("secret=****");
		assertThat(properties.signingKey().getAlgorithm()).isEqualTo("HmacSHA512");
	}

}
