package com.ecommerce.catalog.application.port.in;

import java.math.BigDecimal;

/** Catalog administration. Callers must be administrators (enforced by the web layer's security rules). */
public interface ManageProductsUseCase {

	/**
	 * @throws com.ecommerce.shared.domain.BusinessRuleException if the category does not exist
	 */
	ProductView create(ProductDetails details);

	/**
	 * Replaces the editable fields of a product.
	 *
	 * @param expectedVersion the version the edit was based on
	 * @throws com.ecommerce.shared.domain.ResourceNotFoundException if there is no such product
	 * @throws com.ecommerce.catalog.domain.ProductModifiedException if the product changed since
	 *         {@code expectedVersion} (another edit, or stock sold by an order)
	 * @throws com.ecommerce.shared.domain.BusinessRuleException if the category does not exist
	 */
	ProductView update(Long id, long expectedVersion, ProductDetails details);

	/**
	 * Soft delete: the product leaves the catalog and can no longer be ordered, but
	 * past orders keep pointing to it. Deactivating an inactive product does nothing.
	 *
	 * @throws com.ecommerce.shared.domain.ResourceNotFoundException if there is no such product
	 */
	void deactivate(Long id);

	/** The fields an administrator sets. Id, version and the active flag are never part of it. */
	record ProductDetails(String name, String description, BigDecimal price, int stock, String imageUrl,
			Long categoryId) {
	}

}
