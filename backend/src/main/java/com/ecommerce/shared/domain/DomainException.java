package com.ecommerce.shared.domain;

/**
 * Base type for exceptions that express a business outcome. Their messages are
 * written for API clients and are returned as the {@code detail} of the error
 * response, so they must never contain internal data (SQL, stack traces, secrets).
 */
public abstract class DomainException extends RuntimeException {

	protected DomainException(String message) {
		super(message);
	}

}
