package com.ecommerce.identity.domain;

import com.ecommerce.shared.domain.ConflictException;

public class EmailAlreadyUsedException extends ConflictException {

	public EmailAlreadyUsedException() {
		super("An account with this email already exists.");
	}

}
