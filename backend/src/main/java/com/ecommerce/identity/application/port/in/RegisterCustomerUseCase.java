package com.ecommerce.identity.application.port.in;

public interface RegisterCustomerUseCase {

	/**
	 * Creates a customer account and signs the customer in.
	 *
	 * @throws com.ecommerce.identity.domain.EmailAlreadyUsedException if the email is taken
	 */
	AuthResult register(RegisterCustomerCommand command);

	record RegisterCustomerCommand(String email, String password, String fullName) {

		@Override
		public String toString() {
			return "RegisterCustomerCommand[email=%s, password=****, fullName=%s]".formatted(email, fullName);
		}

	}

}
