package com.ecommerce.orders.domain;

import com.ecommerce.shared.domain.ConflictException;

/** The idempotency key already created an order with different contents. Maps to 409. */
public class IdempotencyKeyReusedException extends ConflictException {

	public IdempotencyKeyReusedException() {
		super("This Idempotency-Key was already used for a different order. Use a new key for a new order.");
	}

}
