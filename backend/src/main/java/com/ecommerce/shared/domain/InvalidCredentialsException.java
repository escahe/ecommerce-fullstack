package com.ecommerce.shared.domain;

/**
 * Login failed. The message is the same whether the email is unknown or the
 * password is wrong, so a response never reveals which accounts exist.
 */
public class InvalidCredentialsException extends DomainException {

	public InvalidCredentialsException() {
		super("Invalid email or password.");
	}

}
