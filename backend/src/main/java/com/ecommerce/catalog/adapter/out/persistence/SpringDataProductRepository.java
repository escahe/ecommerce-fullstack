package com.ecommerce.catalog.adapter.out.persistence;

import java.util.Optional;

import com.ecommerce.catalog.domain.Product;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface SpringDataProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

	/** The search query, with the category joined so listing a page runs no extra query per product. */
	@Override
	@EntityGraph(attributePaths = "category")
	Page<Product> findAll(@Nullable Specification<Product> spec, Pageable pageable);

	@EntityGraph(attributePaths = "category")
	Optional<Product> findWithCategoryById(Long id);

	// One conditional statement: concurrent orders never read-modify-write the stock, so
	// they cannot oversell and need no retries. It also bumps the version, so an admin
	// edit based on a stale read of the product fails instead of overwriting sold stock.
	// The persistence context is not cleared, so an order being built in the same
	// transaction stays managed; a Product already loaded there keeps its old stock value.
	@Modifying(flushAutomatically = true)
	@Query("""
			update Product p
			set p.stock = p.stock - :quantity, p.version = p.version + 1,
			    p.updatedAt = current_timestamp
			where p.id = :id and p.active = true and p.stock >= :quantity
			""")
	int decrementStock(@Param("id") Long id, @Param("quantity") int quantity);

}
