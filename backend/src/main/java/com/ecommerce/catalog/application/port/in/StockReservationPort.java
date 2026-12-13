package com.ecommerce.catalog.application.port.in;

import java.util.List;
import java.util.SortedMap;

import com.ecommerce.catalog.domain.Product;

/**
 * Takes stock for an order. It must run inside the caller's transaction, so a
 * failure later in the order (or a rollback) gives every unit back.
 */
public interface StockReservationPort {

	/**
	 * Checks that every product exists and is active, then decrements the stock of
	 * each one with a single conditional statement, in ascending product id order.
	 *
	 * @param quantities product id to quantity; iterated in ascending id order
	 * @return the products, in ascending id order, for the price and name snapshot
	 * @throws com.ecommerce.shared.domain.BusinessRuleException if a product does not exist or is inactive
	 * @throws com.ecommerce.catalog.domain.InsufficientStockException if a product has fewer units left
	 * @throws org.springframework.transaction.IllegalTransactionStateException if called without a transaction
	 */
	List<Product> reserve(SortedMap<Long, Integer> quantities);

}
