package com.ecommerce.identity.application.port.in;

import java.util.UUID;

public interface GetCurrentUserQuery {

	/**
	 * @param publicId the user's public id, as carried by the access token
	 * @throws com.ecommerce.shared.domain.ResourceNotFoundException if the user no longer exists
	 */
	UserView currentUser(UUID publicId);

}
