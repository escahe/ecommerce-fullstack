package com.ecommerce.catalog.adapter.out.persistence;

import com.ecommerce.catalog.domain.Product;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface SpringDataProductRepository extends JpaRepository<Product, Long> {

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
