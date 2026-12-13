package com.ecommerce.catalog.application.port.in;

import com.ecommerce.catalog.domain.Category;

public record CategoryView(Long id, String name) {

	public static CategoryView from(Category category) {
		return new CategoryView(category.getId(), category.getName());
	}

}
