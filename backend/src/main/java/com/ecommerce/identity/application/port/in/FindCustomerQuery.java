package com.ecommerce.identity.application.port.in;

import java.util.Optional;
import java.util.UUID;

import com.ecommerce.identity.domain.Customer;

/**
 * Lets other modules (orders) reach a customer without seeing identity's
 * repositories. It returns the entity because an order references its customer;
 * call it inside the caller's transaction so the entity stays managed.
 */
public interface FindCustomerQuery {

	/** The customer with this public id; empty if there is none or the user is not a customer. */
	Optional<Customer> findCustomer(UUID publicId);

}
