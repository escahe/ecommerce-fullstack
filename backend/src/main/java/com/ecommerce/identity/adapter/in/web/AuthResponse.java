package com.ecommerce.identity.adapter.in.web;

import com.ecommerce.identity.application.port.in.AuthResult;

/**
 * @param accessToken the JWT to send as {@code Authorization: Bearer <token>}
 * @param tokenType always {@code Bearer}
 * @param expiresIn token lifetime in seconds
 * @param user the signed-in user
 */
record AuthResponse(String accessToken, String tokenType, long expiresIn, UserResponse user) {

	static AuthResponse from(AuthResult result) {
		return new AuthResponse(result.accessToken(), "Bearer", result.expiresInSeconds(),
				UserResponse.from(result.user()));
	}

	@Override
	public String toString() {
		return "AuthResponse[accessToken=****, tokenType=%s, expiresIn=%d, user=%s]".formatted(tokenType, expiresIn,
				user);
	}

}
