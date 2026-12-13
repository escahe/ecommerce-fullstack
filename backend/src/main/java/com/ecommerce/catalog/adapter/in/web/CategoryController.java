package com.ecommerce.catalog.adapter.in.web;

import java.time.Duration;
import java.util.List;

import com.ecommerce.catalog.application.port.in.ListCategoriesQuery;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/categories")
@Tag(name = "Products")
class CategoryController {

	/** Categories change only with a release. */
	static final CacheControl CACHE = CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic();

	private final ListCategoriesQuery listCategories;

	CategoryController(ListCategoriesQuery listCategories) {
		this.listCategories = listCategories;
	}

	@GetMapping
	@SecurityRequirements
	@Operation(summary = "Every category, ordered by name")
	ResponseEntity<List<CategoryResponse>> list() {
		return ResponseEntity.ok()
			.cacheControl(CACHE)
			.body(listCategories.listCategories().stream().map(CategoryResponse::from).toList());
	}

}
