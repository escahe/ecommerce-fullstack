package com.ecommerce.shared.security;

import java.time.Duration;
import java.util.Base64;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Signing settings for the access tokens. The application refuses to start when
 * the secret is missing, is not Base64 or is shorter than 512 bits, in every profile.
 *
 * @param secret Base64-encoded HMAC key, at least 64 bytes (512 bits), from {@code JWT_SECRET}
 * @param issuer value of the {@code iss} claim, checked on every request
 * @param audience value of the {@code aud} claim, checked on every request
 * @param expiry lifetime of an access token
 * @param keyId value of the {@code kid} header, changed when the key is rotated
 */
@ConfigurationProperties("app.security.jwt")
public record JwtProperties(String secret, String issuer, String audience, Duration expiry, String keyId) {

	/** HS512 needs a key at least as long as its 512-bit output. */
	public static final int MIN_SECRET_BYTES = 64;

	public JwtProperties {
		requireText(issuer, "issuer");
		requireText(audience, "audience");
		requireText(keyId, "key-id");
		if (expiry == null || expiry.isNegative() || expiry.isZero()) {
			throw new IllegalArgumentException("app.security.jwt.expiry must be a positive duration");
		}
		// Validates without ever putting the secret in the message.
		decode(secret);
	}

	/** The HMAC-SHA-512 signing and verification key. */
	public SecretKey signingKey() {
		return new SecretKeySpec(decode(secret), "HmacSHA512");
	}

	@Override
	public String toString() {
		return "JwtProperties[issuer=%s, audience=%s, expiry=%s, keyId=%s, secret=****]".formatted(issuer, audience,
				expiry, keyId);
	}

	private static byte[] decode(String secret) {
		if (secret == null || secret.isBlank()) {
			throw new IllegalArgumentException("app.security.jwt.secret (JWT_SECRET) is required");
		}
		byte[] key;
		try {
			key = Base64.getDecoder().decode(secret.strip());
		}
		catch (IllegalArgumentException ex) {
			throw new IllegalArgumentException("app.security.jwt.secret (JWT_SECRET) must be Base64-encoded");
		}
		if (key.length < MIN_SECRET_BYTES) {
			throw new IllegalArgumentException("app.security.jwt.secret (JWT_SECRET) must be at least "
					+ MIN_SECRET_BYTES + " bytes (512 bits); generate one with: openssl rand -base64 64");
		}
		return key;
	}

	private static void requireText(String value, String name) {
		if (value == null || value.isBlank()) {
			throw new IllegalArgumentException("app.security.jwt." + name + " is required");
		}
	}

}
