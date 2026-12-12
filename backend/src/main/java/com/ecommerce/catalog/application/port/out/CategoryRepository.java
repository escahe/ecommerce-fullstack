package com.ecommerce.catalog.application.port.out;

import java.util.List;
import java.util.Optional;

import com.ecommerce.catalog.domain.Category;

public interface CategoryRepository {

	Category save(Category category);

	Optional<Category> findById(Long id);

	List<Category> findAllOrderedByName();

}
