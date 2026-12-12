package com.ecommerce.identity.adapter.out.security;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.ecommerce.identity.application.port.out.TokenIssuer;
import com.ecommerce.identity.domain.User;
import com.ecommerce.shared.security.JwtConfig;
import com.ecommerce.shared.security.JwtProperties;

import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/**
 * Issues the access token: {@code sub} is the user's public id (a random UUID, never
 * the internal key), plus {@code email},
 * {@code role}, {@code iss}, {@code aud}, {@code iat}, {@code exp} and a unique
 * {@code jti}. The header names the algorithm and the key ({@code kid}).
 */
@Component
class JwtTokenIssuer implements TokenIssuer {

	private final JwtEncoder encoder;

	private final JwtProperties properties;

	private final Clock clock;

	JwtTokenIssuer(JwtEncoder encoder, JwtProperties properties, Clock clock) {
		this.encoder = encoder;
		this.properties = properties;
		this.clock = clock;
	}

	@Override
	public IssuedToken issue(User user) {
		Instant now = clock.instant();
		JwsHeader header = JwsHeader.with(JwtConfig.ALGORITHM).keyId(properties.keyId()).type("JWT").build();
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.id(UUID.randomUUID().toString())
			.issuer(properties.issuer())
			.audience(List.of(properties.audience()))
			.subject(user.getPublicId().toString())
			.issuedAt(now)
			.expiresAt(now.plus(properties.expiry()))
			.claim(JwtConfig.EMAIL_CLAIM, user.getEmail())
			.claim(JwtConfig.ROLE_CLAIM, user.getRole().name())
			.build();
		String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
		return new IssuedToken(token, properties.expiry());
	}

}
