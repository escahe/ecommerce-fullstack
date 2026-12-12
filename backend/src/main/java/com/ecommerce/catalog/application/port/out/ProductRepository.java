package com.ecommerce.catalog.application.port.out;

import java.util.Optional;

import com.ecommerce.catalog.domain.Product;

public interface ProductRepository {

	Product save(Product product);

	Optional<Product> findById(Long id);

	/**
	 * Takes {@code quantity} units of an active product's stock in one conditional
	 * statement. The row lock is held only for that statement, and the condition
	 * makes overselling impossible, so concurrent orders need no retries.
	 *
	 * @return {@code true} if the stock was decremented, {@code false} if the product
	 *         does not exist, is inactive or has fewer than {@code quantity} units
	 */
	boolean decrementStock(Long productId, int quantity);

}
