package com.ecommerce.shared.logging;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class SensitiveDataTest {

	@Test
	void keepsOnlyTheFirstLetterAndTheDomain() {
		assertThat(SensitiveData.maskEmail("jane.doe@example.com")).isEqualTo("j***@example.com");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "   ", "no-at-sign", "@example.com" })
	void masksAnythingThatIsNotAnEmailCompletely(String value) {
		assertThat(SensitiveData.maskEmail(value)).isEqualTo("***");
	}

}
