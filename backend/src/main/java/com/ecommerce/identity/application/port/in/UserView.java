package com.ecommerce.identity.application.port.in;

import java.util.UUID;

import com.ecommerce.identity.domain.Role;
import com.ecommerce.identity.domain.User;

/**
 * What the use cases return about a user: never the entity, the internal id or
 * the password hash.
 */
public record UserView(UUID publicId, String email, String fullName, Role role) {

	public static UserView from(User user) {
		return new UserView(user.getPublicId(), user.getEmail(), user.getFullName(), user.getRole());
	}

}
