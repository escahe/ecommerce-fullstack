package com.ecommerce.catalog.adapter.in.web;

import java.math.BigDecimal;

import com.ecommerce.catalog.application.port.in.ProductView;

/**
 * @param active {@code false} once the product is removed from the catalog; it can no longer be ordered
 * @param version send it back when editing the product
 */
record ProductResponse(Long id, String name, String description, BigDecimal price, int stock, String imageUrl,
		boolean active, CategoryResponse category, long version) {

	static ProductResponse from(ProductView product) {
		return new ProductResponse(product.id(), product.name(), product.description(), product.price(),
				product.stock(), product.imageUrl(), product.active(), CategoryResponse.from(product.category()),
				product.version());
	}

}
