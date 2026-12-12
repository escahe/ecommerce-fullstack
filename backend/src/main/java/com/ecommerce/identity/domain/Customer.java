package com.ecommerce.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** A user who places orders. Created by self-registration. */
@Entity
@DiscriminatorValue(Role.CUSTOMER_VALUE)
public class Customer extends User {

	@Column(name = "shipping_address")
	private String shippingAddress;

	@Column(length = 30)
	private String phone;

	protected Customer() {
		// for JPA
	}

	public Customer(String email, String passwordHash, String fullName) {
		super(email, passwordHash, fullName);
	}

	@Override
	public Role getRole() {
		return Role.CUSTOMER;
	}

	public String getShippingAddress() {
		return shippingAddress;
	}

	public String getPhone() {
		return phone;
	}

	public void updateContactDetails(String shippingAddress, String phone) {
		this.shippingAddress = shippingAddress;
		this.phone = phone;
	}

}
