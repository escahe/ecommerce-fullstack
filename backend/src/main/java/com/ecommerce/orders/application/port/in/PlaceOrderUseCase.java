package com.ecommerce.orders.application.port.in;

import java.util.List;
import java.util.UUID;

import com.ecommerce.orders.domain.OrderLines.Line;

public interface PlaceOrderUseCase {

	/**
	 * Places an order: checks every product, takes the stock, snapshots names and
	 * prices and computes the total, all in one transaction.
	 *
	 * <p>With an idempotency key, a retry of the same request returns the order the
	 * first attempt created (also when both attempts run at the same time), and
	 * reusing the key for a different request is rejected.
	 *
	 * @throws com.ecommerce.shared.domain.BusinessRuleException if a line breaks a limit or a
	 *         product does not exist or is inactive (422)
	 * @throws com.ecommerce.catalog.domain.InsufficientStockException if a product has fewer units left (409)
	 * @throws com.ecommerce.orders.domain.IdempotencyKeyReusedException if the key belongs to a different order (409)
	 * @throws com.ecommerce.shared.domain.ResourceNotFoundException if the customer no longer exists
	 */
	PlacedOrder place(PlaceOrderCommand command);

	/**
	 * @param customerId the customer's public id, from the access token
	 * @param idempotencyKey optional; {@code null} means every call creates an order
	 */
	record PlaceOrderCommand(UUID customerId, List<Line> lines, String idempotencyKey) {

		public PlaceOrderCommand {
			lines = lines == null ? List.of() : List.copyOf(lines);
		}

	}

	/**
	 * @param replayed {@code true} if the order already existed for this idempotency key
	 */
	record PlacedOrder(OrderView order, boolean replayed) {
	}

}
