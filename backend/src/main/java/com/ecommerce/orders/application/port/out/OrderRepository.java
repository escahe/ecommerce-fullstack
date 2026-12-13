package com.ecommerce.orders.application.port.out;

import java.util.Optional;
import java.util.UUID;

import com.ecommerce.orders.domain.Order;
import com.ecommerce.shared.application.PageQuery;
import com.ecommerce.shared.application.PageResult;

/** Orders are looked up by public ids only: the customer's comes from the token, the order's from the URL. */
public interface OrderRepository {

	/**
	 * Saves and flushes, so a duplicate idempotency key fails here, inside the
	 * caller's transaction, and not later at commit time.
	 */
	Order saveAndFlush(Order order);

	/**
	 * An order with its lines, only if it belongs to the customer. Another
	 * customer's order is reported as absent, which does not reveal that it exists.
	 */
	Optional<Order> findByPublicIdAndCustomer(UUID orderId, UUID customerId);

	/** The order an idempotency key created for this customer, with its lines. */
	Optional<Order> findByCustomerAndIdempotencyKey(UUID customerId, String idempotencyKey);

	/** The customer's orders, newest first. Lines are loaded in one batch per page. */
	PageResult<Order> findByCustomer(UUID customerId, PageQuery pageQuery);

}
