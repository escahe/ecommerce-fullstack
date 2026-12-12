package com.ecommerce.identity.domain;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** A user who manages the catalog. Admins are not created through the public API. */
@Entity
@DiscriminatorValue(Role.ADMIN_VALUE)
public class Admin extends User {

	protected Admin() {
		// for JPA
	}

	public Admin(String email, String passwordHash, String fullName) {
		super(email, passwordHash, fullName);
	}

	@Override
	public Role getRole() {
		return Role.ADMIN;
	}

}
