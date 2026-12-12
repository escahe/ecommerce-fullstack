package com.ecommerce.identity.application.port.in;

public interface LoginUseCase {

	/**
	 * Checks the credentials and issues an access token.
	 *
	 * @throws com.ecommerce.shared.domain.InvalidCredentialsException if the email is
	 *         unknown or the password is wrong (one message for both)
	 */
	AuthResult login(LoginCommand command);

	record LoginCommand(String email, String password) {

		@Override
		public String toString() {
			return "LoginCommand[email=%s, password=****]".formatted(email);
		}

	}

}
