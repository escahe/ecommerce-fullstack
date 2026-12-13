package com.ecommerce.catalog.application.port.out;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.ecommerce.catalog.application.port.in.ProductSearchCriteria;
import com.ecommerce.catalog.application.port.in.ProductSort;
import com.ecommerce.catalog.domain.Product;
import com.ecommerce.shared.application.PageQuery;
import com.ecommerce.shared.application.PageResult;

public interface ProductRepository {

	Product save(Product product);

	/** Saves and writes the changes now, so the returned product has its new version. */
	Product saveAndFlush(Product product);

	Optional<Product> findById(Long id);

	/** The products with these ids that exist, in one query, in no particular order. */
	List<Product> findAllById(Collection<Long> ids);

	/** Like {@link #findById(Long)}, with the category fetched in the same query. */
	Optional<Product> findByIdWithCategory(Long id);

	/**
	 * One page of active products matching every given filter, with their categories
	 * fetched in the same query (no N+1).
	 */
	PageResult<Product> search(ProductSearchCriteria criteria, PageQuery page, ProductSort sort);

	/**
	 * Takes {@code quantity} units of an active product's stock in one conditional
	 * statement. The row lock is held only for that statement, and the condition
	 * makes overselling impossible, so concurrent orders need no retries.
	 *
	 * @return {@code true} if the stock was decremented, {@code false} if the product
	 *         does not exist, is inactive or has fewer than {@code quantity} units
	 */
	boolean decrementStock(Long productId, int quantity);

}
