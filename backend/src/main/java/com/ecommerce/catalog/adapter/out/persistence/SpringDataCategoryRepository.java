package com.ecommerce.catalog.adapter.out.persistence;

import java.util.List;

import com.ecommerce.catalog.domain.Category;

import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataCategoryRepository extends JpaRepository<Category, Long> {

	List<Category> findAllByOrderByNameAsc();

}
