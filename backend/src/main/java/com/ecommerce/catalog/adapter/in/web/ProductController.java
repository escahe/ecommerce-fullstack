package com.ecommerce.catalog.adapter.in.web;

import java.net.URI;
import java.time.Duration;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import com.ecommerce.catalog.application.port.in.GetProductQuery;
import com.ecommerce.catalog.application.port.in.ManageProductsUseCase;
import com.ecommerce.catalog.application.port.in.SearchProductsQuery;
import com.ecommerce.shared.web.PageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The catalog. Reads are public and cacheable; writes are for administrators only,
 * checked by the URL rules in {@code SecurityConfig} before the body is read and
 * again here, so a new write endpoint cannot be left open by mistake.
 */
@RestController
@RequestMapping("/api/products")
@Tag(name = "Products")
class ProductController {

	/** The list may be up to 30 s old in a cache; orders always check price and stock on the server. */
	static final CacheControl LIST_CACHE = CacheControl.maxAge(Duration.ofSeconds(30)).cachePublic();

	/** The detail feeds edits and the cart, so it is always revalidated (cheap with the ETag: 304). */
	static final CacheControl DETAIL_CACHE = CacheControl.noCache().cachePublic();

	private final SearchProductsQuery searchProducts;

	private final GetProductQuery getProduct;

	private final ManageProductsUseCase manageProducts;

	ProductController(SearchProductsQuery searchProducts, GetProductQuery getProduct,
			ManageProductsUseCase manageProducts) {
		this.searchProducts = searchProducts;
		this.getProduct = getProduct;
		this.manageProducts = manageProducts;
	}

	@GetMapping
	@SecurityRequirements
	@Operation(summary = "Search the catalog",
			description = "Active products only. Filters combine with AND. Paginated, at most 100 per page.")
	ResponseEntity<PageResponse<ProductResponse>> search(@Valid @ParameterObject ProductSearchRequest request) {
		var page = searchProducts.search(request.criteria(), request.pageQuery(), request.productSort());
		return ResponseEntity.ok().cacheControl(LIST_CACHE).body(PageResponse.from(page, ProductResponse::from));
	}

	@GetMapping("/{id}")
	@SecurityRequirements
	@Operation(summary = "A product by id",
			description = "Also returns deactivated products (active = false), which past orders still refer to.")
	ResponseEntity<ProductResponse> get(@PathVariable @Positive Long id) {
		return ResponseEntity.ok().cacheControl(DETAIL_CACHE).body(ProductResponse.from(getProduct.getProduct(id)));
	}

	@PostMapping
	@PreAuthorize("hasRole('ADMIN')")
	@Operation(summary = "Create a product (admin)", description = "422 if the category does not exist.")
	ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
		ProductResponse product = ProductResponse.from(manageProducts.create(request.details()));
		return ResponseEntity.created(URI.create("/api/products/" + product.id())).body(product);
	}

	@PutMapping("/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	@Operation(summary = "Edit a product (admin)",
			description = "Send the version from the product response; 409 if the product changed since then.")
	ProductResponse update(@PathVariable @Positive Long id, @Valid @RequestBody ProductUpdateRequest request) {
		return ProductResponse.from(manageProducts.update(id, request.version(), request.details()));
	}

	@DeleteMapping("/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	@Operation(summary = "Remove a product from the catalog (admin)",
			description = "Soft delete: past orders keep it. Removing it again is a no-op.")
	ResponseEntity<Void> delete(@PathVariable @Positive Long id) {
		manageProducts.deactivate(id);
		return ResponseEntity.noContent().build();
	}

}
