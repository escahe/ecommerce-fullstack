package com.ecommerce.identity.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PasswordTest {

	private final Password.Validator validator = new Password.Validator();

	@ParameterizedTest
	@ValueSource(strings = { "12345678", "correct horse battery staple",
			"123456789012345678901234567890123456789012345678901234567890123456789012" })
	void acceptsEightToSeventyTwoCharacters(String password) {
		assertThat(validator.isValid(password, null)).isTrue();
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "1234567", "1234567890123456789012345678901234567890123456789012345678901234567890123" })
	void rejectsShorterOrLongerPasswords(String password) {
		assertThat(validator.isValid(password, null)).isFalse();
	}

	@Test
	void rejectsPasswordsOverSeventyTwoBytes() {
		// 40 characters, 80 bytes in UTF-8: BCrypt would silently ignore half of it.
		assertThat(validator.isValid("é".repeat(40), null)).isFalse();
		assertThat(validator.isValid("é".repeat(36), null)).isTrue();
	}

	@Test
	void leavesNullToNotNull() {
		assertThat(validator.isValid(null, null)).isTrue();
	}

}
