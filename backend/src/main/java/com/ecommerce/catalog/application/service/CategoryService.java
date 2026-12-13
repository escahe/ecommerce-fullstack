package com.ecommerce.catalog.application.service;

import java.util.List;

import com.ecommerce.catalog.application.port.in.CategoryView;
import com.ecommerce.catalog.application.port.in.ListCategoriesQuery;
import com.ecommerce.catalog.application.port.out.CategoryRepository;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CategoryService implements ListCategoriesQuery {

	static final String CACHE = "categories";

	private final CategoryRepository categories;

	CategoryService(CategoryRepository categories) {
		this.categories = categories;
	}

	/** Cached per instance (Caffeine, see application.yml); the cached list is immutable. */
	@Override
	@Cacheable(CACHE)
	@Transactional(readOnly = true)
	public List<CategoryView> listCategories() {
		return categories.findAllOrderedByName().stream().map(CategoryView::from).toList();
	}

}
