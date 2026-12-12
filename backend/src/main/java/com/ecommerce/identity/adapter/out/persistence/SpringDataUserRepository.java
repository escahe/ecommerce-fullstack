package com.ecommerce.identity.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;

import com.ecommerce.identity.domain.User;

import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataUserRepository extends JpaRepository<User, Long> {

	Optional<User> findByPublicId(UUID publicId);

	Optional<User> findByEmail(String email);

	boolean existsByEmail(String email);

}
