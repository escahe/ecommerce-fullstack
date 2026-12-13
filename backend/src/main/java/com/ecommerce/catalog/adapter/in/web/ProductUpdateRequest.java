package com.ecommerce.catalog.adapter.in.web;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import com.ecommerce.catalog.application.port.in.ManageProductsUseCase.ProductDetails;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Body of {@code PUT /api/products/{id}}: the same fields as a new product plus the
 * version the edit is based on (from the product response). A stale version gets a 409.
 */
record ProductUpdateRequest(@NotBlank @Size(max = 120) String name, @Size(max = 2000) String description,
		@NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal price,
		@NotNull @Min(0) @Max(ProductRequest.MAX_STOCK) Integer stock,
		@Size(max = 500) @Pattern(regexp = ProductRequest.IMAGE_URL, message = "must be an http or https URL") String imageUrl,
		@NotNull @Positive Long categoryId,
		@Schema(description = "The version of the product this edit is based on") @NotNull @PositiveOrZero Long version) {

	ProductUpdateRequest {
		name = name == null ? null : name.strip();
		description = description == null || description.isBlank() ? null : description.strip();
		imageUrl = imageUrl == null || imageUrl.isBlank() ? null : imageUrl.strip();
	}

	ProductDetails details() {
		return new ProductDetails(name, description, price, stock, imageUrl, categoryId);
	}

}
