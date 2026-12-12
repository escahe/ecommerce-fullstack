package com.ecommerce.identity.application.port.out;

import java.util.Optional;
import java.util.UUID;

import com.ecommerce.identity.domain.User;

/** Persistence of users, as the identity use cases need it. */
public interface UserRepository {

	<T extends User> T save(T user);

	Optional<User> findByPublicId(UUID publicId);

	/** Looks the email up after normalizing it (trimmed, lower-case). */
	Optional<User> findByEmail(String email);

	boolean existsByEmail(String email);

}
