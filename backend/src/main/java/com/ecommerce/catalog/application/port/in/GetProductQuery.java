package com.ecommerce.catalog.application.port.in;

public interface GetProductQuery {

	/**
	 * A product by id, active or not: past orders still link to a deactivated
	 * product, and the {@code active} flag tells the client it cannot be bought.
	 *
	 * @throws com.ecommerce.shared.domain.ResourceNotFoundException if there is no such product
	 */
	ProductView getProduct(Long id);

}
