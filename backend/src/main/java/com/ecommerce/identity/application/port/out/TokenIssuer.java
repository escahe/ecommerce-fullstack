package com.ecommerce.identity.application.port.out;

import java.time.Duration;

import com.ecommerce.identity.domain.User;

public interface TokenIssuer {

	IssuedToken issue(User user);

	record IssuedToken(String value, Duration lifetime) {

		@Override
		public String toString() {
			return "IssuedToken[value=****, lifetime=%s]".formatted(lifetime);
		}

	}

}
