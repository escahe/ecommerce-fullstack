package com.ecommerce.catalog.adapter.out.persistence;

import java.util.List;
import java.util.Optional;

import com.ecommerce.catalog.application.port.out.CategoryRepository;
import com.ecommerce.catalog.domain.Category;

import org.springframework.stereotype.Repository;

@Repository
class CategoryPersistenceAdapter implements CategoryRepository {

	private final SpringDataCategoryRepository categories;

	CategoryPersistenceAdapter(SpringDataCategoryRepository categories) {
		this.categories = categories;
	}

	@Override
	public Category save(Category category) {
		return categories.save(category);
	}

	@Override
	public Optional<Category> findById(Long id) {
		return categories.findById(id);
	}

	@Override
	public List<Category> findAllOrderedByName() {
		return categories.findAllByOrderByNameAsc();
	}

}
