package com.ecommerce.shared.security;

import java.util.List;
import java.util.UUID;

import javax.crypto.SecretKey;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.OctetSequenceKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * The one place where the token algorithm and key are chosen (crypto-agility):
 * moving to another algorithm, such as ML-DSA once JOSE supports it, or rotating
 * the key changes this class and the configuration, not the callers.
 *
 * <p>Tokens are signed with HMAC-SHA-512 (HS512). The decoder accepts only HS512
 * with this key, so tokens signed with another algorithm, unsigned tokens
 * ({@code alg: none}) or tokens signed with another key are rejected. It also checks
 * expiry, not-before, issuer and audience.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(JwtProperties.class)
public class JwtConfig {

	public static final MacAlgorithm ALGORITHM = MacAlgorithm.HS512;

	/** Claim that carries the user's role; it becomes the {@code ROLE_<role>} authority. */
	public static final String ROLE_CLAIM = "role";

	public static final String EMAIL_CLAIM = "email";

	@Bean
	JwtEncoder jwtEncoder(JwtProperties properties) {
		OctetSequenceKey key = new OctetSequenceKey.Builder(properties.signingKey()).keyID(properties.keyId())
			.algorithm(JWSAlgorithm.HS512)
			.keyUse(KeyUse.SIGNATURE)
			.build();
		return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)));
	}

	@Bean
	JwtDecoder jwtDecoder(JwtProperties properties) {
		SecretKey key = properties.signingKey();
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(ALGORITHM).build();
		OAuth2TokenValidator<Jwt> audience = new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
				aud -> aud != null && aud.contains(properties.audience()));
		// The subject is a user's public id; anything else is not a token this application issued.
		OAuth2TokenValidator<Jwt> subject = new JwtClaimValidator<String>(JwtClaimNames.SUB, JwtConfig::isUuid);
		decoder.setJwtValidator(
				new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(properties.issuer()),
						audience, subject));
		return decoder;
	}

	private static boolean isUuid(String value) {
		if (value == null) {
			return false;
		}
		try {
			// fromString also accepts short forms such as "1-1-1-1-1"; only the canonical form is valid.
			return UUID.fromString(value).toString().equalsIgnoreCase(value);
		}
		catch (IllegalArgumentException ex) {
			return false;
		}
	}

}
