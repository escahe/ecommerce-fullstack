package com.ecommerce.shared.domain;

/**
 * The request is well-formed but breaks a business rule (for example, ordering an
 * inactive product). Maps to 422.
 */
public class BusinessRuleException extends DomainException {

	public BusinessRuleException(String message) {
		super(message);
	}

}
