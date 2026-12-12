package com.ecommerce.identity.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;

import com.ecommerce.identity.application.port.out.UserRepository;
import com.ecommerce.identity.domain.User;

import org.springframework.stereotype.Repository;

@Repository
class UserPersistenceAdapter implements UserRepository {

	private final SpringDataUserRepository users;

	UserPersistenceAdapter(SpringDataUserRepository users) {
		this.users = users;
	}

	@Override
	public <T extends User> T save(T user) {
		return users.save(user);
	}

	@Override
	public Optional<User> findByPublicId(UUID publicId) {
		return users.findByPublicId(publicId);
	}

	@Override
	public Optional<User> findByEmail(String email) {
		return users.findByEmail(User.normalizeEmail(email));
	}

	@Override
	public boolean existsByEmail(String email) {
		return users.existsByEmail(User.normalizeEmail(email));
	}

}
