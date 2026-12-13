package com.ecommerce.catalog.adapter.in.web;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import com.ecommerce.catalog.application.port.in.ProductSearchCriteria;
import com.ecommerce.catalog.application.port.in.ProductSort;
import com.ecommerce.shared.application.PageQuery;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Query parameters of {@code GET /api/products}. Every filter is optional.
 *
 * @param page zero-based; capped because deep offsets get slow
 * @param size from 1 to {@value PageQuery#MAX_SIZE}
 */
@ValidPriceRange
record ProductSearchRequest(
		@Schema(description = "Case-insensitive, matches part of the name") @Size(max = 120) String name,
		@Positive Long categoryId,
		@DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal minPrice,
		@DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal maxPrice,
		@Schema(defaultValue = "0") @Min(0) @Max(MAX_PAGE) Integer page,
		@Schema(defaultValue = "20") @Min(1) @Max(PageQuery.MAX_SIZE) Integer size,
		@Schema(description = "name, price or createdAt, optionally followed by ,asc or ,desc",
				defaultValue = "name,asc", example = "price,desc") @Pattern(regexp = ProductSort.PATTERN,
						message = "must be name, price or createdAt, optionally followed by ,asc or ,desc") String sort) {

	static final int MAX_PAGE = 10_000;

	static final int DEFAULT_SIZE = 20;

	ProductSearchCriteria criteria() {
		return new ProductSearchCriteria(name, categoryId, minPrice, maxPrice);
	}

	PageQuery pageQuery() {
		return new PageQuery(page == null ? 0 : page, size == null ? DEFAULT_SIZE : size);
	}

	ProductSort productSort() {
		return ProductSort.parse(sort);
	}

}
