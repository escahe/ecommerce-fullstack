package com.ecommerce.identity.domain;

/** The kind of user. Stored as the discriminator of the users table and mapped to authorities. */
public enum Role {

	CUSTOMER, ADMIN;

	/** Discriminator values, kept as constants because annotations need compile-time values. */
	static final String CUSTOMER_VALUE = "CUSTOMER";

	static final String ADMIN_VALUE = "ADMIN";

}
