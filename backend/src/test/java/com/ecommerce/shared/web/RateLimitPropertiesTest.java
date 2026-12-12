package com.ecommerce.shared.web;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNoException;

import java.time.Duration;

import org.junit.jupiter.api.Test;

class RateLimitPropertiesTest {

	@Test
	void acceptsAPositiveLimit() {
		assertThatNoException().isThrownBy(() -> new RateLimitProperties(10, Duration.ofMinutes(1), 1000));
	}

	@Test
	void rejectsSettingsThatWouldDisableOrBreakTheLimit() {
		assertThatIllegalArgumentException().isThrownBy(() -> new RateLimitProperties(0, Duration.ofMinutes(1), 1000));
		assertThatIllegalArgumentException().isThrownBy(() -> new RateLimitProperties(10, Duration.ZERO, 1000));
		assertThatIllegalArgumentException().isThrownBy(() -> new RateLimitProperties(10, null, 1000));
		assertThatIllegalArgumentException().isThrownBy(() -> new RateLimitProperties(10, Duration.ofMinutes(1), 0));
	}

}
