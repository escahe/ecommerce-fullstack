package com.ecommerce.shared.domain;

/**
 * The request is valid but conflicts with the current state of the data (email
 * already used, insufficient stock, idempotency key reused with another body). Maps to 409.
 */
public class ConflictException extends DomainException {

	public ConflictException(String message) {
		super(message);
	}

}
