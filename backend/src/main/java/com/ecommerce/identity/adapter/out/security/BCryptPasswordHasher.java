package com.ecommerce.identity.adapter.out.security;

import java.nio.charset.StandardCharsets;

import com.ecommerce.identity.application.port.out.PasswordHasher;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/** BCrypt with cost 12 (about 4096 rounds). */
@Component
class BCryptPasswordHasher implements PasswordHasher {

	static final int STRENGTH = 12;

	/** BCrypt only uses the first 72 bytes of a password. */
	static final int MAX_PASSWORD_BYTES = 72;

	private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(STRENGTH);

	@Override
	public String hash(String rawPassword) {
		return encoder.encode(rawPassword);
	}

	@Override
	public boolean matches(String rawPassword, String passwordHash) {
		if (rawPassword == null || rawPassword.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
			// Never accepted at registration, so it cannot be a valid password.
			return false;
		}
		return encoder.matches(rawPassword, passwordHash);
	}

}
