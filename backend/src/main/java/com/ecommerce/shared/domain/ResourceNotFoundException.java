package com.ecommerce.shared.domain;

/**
 * The requested resource does not exist, or it is not visible to the current user.
 * Both cases map to 404 so that callers cannot probe for other users' resources.
 */
public class ResourceNotFoundException extends DomainException {

	public ResourceNotFoundException(String resource, Object id) {
		super("%s %s was not found.".formatted(resource, id));
	}

}
