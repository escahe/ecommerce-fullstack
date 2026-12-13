package com.ecommerce.catalog.adapter.out.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.ecommerce.catalog.application.port.in.ProductSearchCriteria;
import com.ecommerce.catalog.application.port.in.ProductSort;
import com.ecommerce.catalog.application.port.out.ProductRepository;
import com.ecommerce.catalog.domain.Product;
import com.ecommerce.shared.application.PageQuery;
import com.ecommerce.shared.application.PageResult;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

@Repository
class ProductPersistenceAdapter implements ProductRepository {

	private final SpringDataProductRepository products;

	ProductPersistenceAdapter(SpringDataProductRepository products) {
		this.products = products;
	}

	@Override
	public Product save(Product product) {
		return products.save(product);
	}

	@Override
	public Product saveAndFlush(Product product) {
		return products.saveAndFlush(product);
	}

	@Override
	public Optional<Product> findById(Long id) {
		return products.findById(id);
	}

	@Override
	public List<Product> findAllById(Collection<Long> ids) {
		return products.findAllById(ids);
	}

	@Override
	public Optional<Product> findByIdWithCategory(Long id) {
		return products.findWithCategoryById(id);
	}

	@Override
	public PageResult<Product> search(ProductSearchCriteria criteria, PageQuery page, ProductSort sort) {
		Page<Product> result = products.findAll(ProductSpecifications.matching(criteria),
				PageRequest.of(page.page(), page.size(), ProductSpecifications.sort(sort)));
		return new PageResult<>(result.getContent(), page.page(), page.size(), result.getTotalElements());
	}

	@Override
	public boolean decrementStock(Long productId, int quantity) {
		if (quantity <= 0) {
			throw new IllegalArgumentException("quantity must be positive");
		}
		return products.decrementStock(productId, quantity) == 1;
	}

}
