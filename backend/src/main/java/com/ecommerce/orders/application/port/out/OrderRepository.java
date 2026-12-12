package com.ecommerce.orders.application.port.out;

import java.util.Optional;

import com.ecommerce.orders.domain.Order;
import com.ecommerce.shared.application.PageQuery;
import com.ecommerce.shared.application.PageResult;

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
	Optional<Order> findByIdAndCustomerId(Long orderId, Long customerId);

	Optional<Order> findByCustomerIdAndIdempotencyKey(Long customerId, String idempotencyKey);

	/** The customer's orders, newest first. Lines are loaded in one batch per page. */
	PageResult<Order> findByCustomerId(Long customerId, PageQuery pageQuery);

}
