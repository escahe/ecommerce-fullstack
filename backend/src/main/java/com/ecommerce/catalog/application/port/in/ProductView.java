package com.ecommerce.catalog.application.port.in;

import java.math.BigDecimal;

import com.ecommerce.catalog.domain.Product;

/**
 * What the catalog use cases return about a product, never the entity itself.
 *
 * @param version optimistic-locking version; an edit must send the version it was based on
 */
public record ProductView(Long id, String name, String description, BigDecimal price, int stock, String imageUrl,
		boolean active, CategoryView category, long version) {

	/** Reads the category too: call it inside the transaction, or with the category already fetched. */
	public static ProductView from(Product product) {
		return new ProductView(product.getId(), product.getName(), product.getDescription(), product.getPrice(),
				product.getStock(), product.getImageUrl(), product.isActive(), CategoryView.from(product.getCategory()),
				product.getVersion());
	}

}
