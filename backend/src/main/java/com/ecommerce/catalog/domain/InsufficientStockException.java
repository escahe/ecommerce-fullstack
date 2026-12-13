package com.ecommerce.catalog.domain;

import com.ecommerce.shared.domain.ConflictException;

/** Fewer units are left than the order asks for. Maps to 409; nothing is reserved. */
public class InsufficientStockException extends ConflictException {

	private final Long productId;

	public InsufficientStockException(Long productId) {
		super("Not enough stock for product %d.".formatted(productId));
		this.productId = productId;
	}

	public Long getProductId() {
		return productId;
	}

}
