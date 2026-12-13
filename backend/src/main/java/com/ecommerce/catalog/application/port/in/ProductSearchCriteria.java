package com.ecommerce.catalog.application.port.in;

import java.math.BigDecimal;

/**
 * Filters for the public catalog search. Every filter is optional; only active
 * products are ever returned.
 *
 * @param name case-insensitive "contains" match on the product name, taken literally
 *        ({@code %} and {@code _} are not wildcards)
 * @param categoryId exact category
 * @param minPrice lowest price, inclusive
 * @param maxPrice highest price, inclusive
 */
public record ProductSearchCriteria(String name, Long categoryId, BigDecimal minPrice, BigDecimal maxPrice) {

	public ProductSearchCriteria {
		name = name == null || name.isBlank() ? null : name.strip();
		if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
			throw new IllegalArgumentException("minPrice must not be greater than maxPrice");
		}
	}

	public static ProductSearchCriteria none() {
		return new ProductSearchCriteria(null, null, null, null);
	}

}
