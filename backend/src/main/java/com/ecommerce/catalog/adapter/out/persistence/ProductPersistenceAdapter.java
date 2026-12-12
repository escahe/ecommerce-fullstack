package com.ecommerce.catalog.adapter.out.persistence;

import java.util.Optional;

import com.ecommerce.catalog.application.port.out.ProductRepository;
import com.ecommerce.catalog.domain.Product;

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
	public Optional<Product> findById(Long id) {
		return products.findById(id);
	}

	@Override
	public boolean decrementStock(Long productId, int quantity) {
		if (quantity <= 0) {
			throw new IllegalArgumentException("quantity must be positive");
		}
		return products.decrementStock(productId, quantity) == 1;
	}

}
