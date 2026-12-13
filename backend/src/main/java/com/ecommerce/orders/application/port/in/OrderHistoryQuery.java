package com.ecommerce.orders.application.port.in;

import java.util.UUID;

import com.ecommerce.shared.application.PageQuery;
import com.ecommerce.shared.application.PageResult;

/** A customer's own orders. Another customer's order is never visible, not even its existence. */
public interface OrderHistoryQuery {

	/** The customer's orders with their lines, newest first. */
	PageResult<OrderView> listOrders(UUID customerId, PageQuery page);

	/**
	 * @throws com.ecommerce.shared.domain.ResourceNotFoundException if there is no such order
	 *         for this customer (also when it belongs to someone else)
	 */
	OrderView getOrder(UUID customerId, UUID orderId);

}
