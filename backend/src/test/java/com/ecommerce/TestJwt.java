package com.ecommerce;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;

/**
 * Test tokens signed directly with Nimbus, independent of the production issuer,
 * so tests can also build tokens the application must reject.
 */
public final class TestJwt {

	/** Test-only key (64 random bytes). */
	public static final String SECRET = "iIm2pNGDOcju9aVlbgPXgyZNDiMQCD/AkcIs7ZSiGvsy0xeD3i98+ySQwqRjUKHZGSjuC5IbnZoyKbeADEe0nQ==";

	public static final String SECRET_PROPERTY = "app.security.jwt.secret=" + SECRET;

	public static final String ISSUER = "ecommerce-backend";

	public static final String AUDIENCE = "ecommerce-frontend";

	private TestJwt() {
	}

	public static Builder token(UUID userId, String role) {
		return new Builder(userId.toString(), role);
	}

	public static String customer(UUID userId) {
		return token(userId, "CUSTOMER").sign();
	}

	public static String admin(UUID userId) {
		return token(userId, "ADMIN").sign();
	}

	public static final class Builder {

		private String subject;

		private final String role;

		private JWSAlgorithm algorithm = JWSAlgorithm.HS512;

		private byte[] key = Base64.getDecoder().decode(SECRET);

		private String issuer = ISSUER;

		private String audience = AUDIENCE;

		private Instant expiresAt = Instant.now().plus(Duration.ofMinutes(15));

		private Builder(String subject, String role) {
			this.subject = subject;
			this.role = role;
		}

		/** Overrides the subject, to build tokens whose subject is not a public id. */
		public Builder subject(String subject) {
			this.subject = subject;
			return this;
		}

		public Builder algorithm(JWSAlgorithm algorithm) {
			this.algorithm = algorithm;
			return this;
		}

		public Builder key(byte[] key) {
			this.key = key;
			return this;
		}

		public Builder issuer(String issuer) {
			this.issuer = issuer;
			return this;
		}

		public Builder audience(String audience) {
			this.audience = audience;
			return this;
		}

		public Builder expiresAt(Instant expiresAt) {
			this.expiresAt = expiresAt;
			return this;
		}

		public String sign() {
			try {
				SignedJWT jwt = new SignedJWT(
						new JWSHeader.Builder(algorithm).type(JOSEObjectType.JWT).keyID("hs512-1").build(), claims());
				jwt.sign(new MACSigner(key));
				return jwt.serialize();
			}
			catch (JOSEException ex) {
				throw new IllegalStateException(ex);
			}
		}

		/** An unsigned token ({@code alg: none}). */
		public String unsigned() {
			return new PlainJWT(claims()).serialize();
		}

		private JWTClaimsSet claims() {
			Instant issuedAt = expiresAt.minus(Duration.ofMinutes(15));
			return new JWTClaimsSet.Builder().subject(subject)
				.issuer(issuer)
				.audience(audience)
				.issueTime(Date.from(issuedAt))
				.expirationTime(Date.from(expiresAt))
				.claim("email", "user@example.com")
				.claim("role", role)
				.build();
		}

	}

}
