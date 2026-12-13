package com.ecommerce.catalog.adapter.in.web;

import com.ecommerce.catalog.application.port.in.CategoryView;

record CategoryResponse(Long id, String name) {

	static CategoryResponse from(CategoryView category) {
		return new CategoryResponse(category.id(), category.name());
	}

}
