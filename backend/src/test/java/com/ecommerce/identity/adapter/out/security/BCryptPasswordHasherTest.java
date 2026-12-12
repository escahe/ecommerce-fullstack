package com.ecommerce.identity.adapter.out.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BCryptPasswordHasherTest {

	private final BCryptPasswordHasher hasher = new BCryptPasswordHasher();

	@Test
	void hashesWithBCryptCost12AndASaltPerHash() {
		String first = hasher.hash("Secret123!");
		String second = hasher.hash("Secret123!");

		assertThat(first).startsWith("$2a$12$").isNotEqualTo(second);
		assertThat(hasher.matches("Secret123!", first)).isTrue();
		assertThat(hasher.matches("Secret123?", first)).isFalse();
	}

	@Test
	void neverMatchesAPasswordLongerThanBCryptAccepts() {
		String hash = hasher.hash("Secret123!");

		assertThat(hasher.matches("x".repeat(73), hash)).isFalse();
		assertThat(hasher.matches(null, hash)).isFalse();
	}

}
