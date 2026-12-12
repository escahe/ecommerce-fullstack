package com.ecommerce.identity.application.port.in;

/**
 * A signed access token for the user.
 *
 * @param accessToken the JWT
 * @param expiresInSeconds token lifetime
 * @param user the authenticated user
 */
public record AuthResult(String accessToken, long expiresInSeconds, UserView user) {

	@Override
	public String toString() {
		return "AuthResult[accessToken=****, expiresInSeconds=%d, user=%s]".formatted(expiresInSeconds, user);
	}

}
