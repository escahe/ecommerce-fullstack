package com.ecommerce.orders.adapter.out.persistence;

import java.util.Optional;

import com.ecommerce.orders.domain.Order;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataOrderRepository extends JpaRepository<Order, Long> {

	/** Order detail: lines fetched in the same query. */
	@EntityGraph(attributePaths = "items")
	Optional<Order> findByIdAndCustomerId(Long id, Long customerId);

	Optional<Order> findByCustomerIdAndIdempotencyKey(Long customerId, String idempotencyKey);

	// No fetch join here: fetching a collection with a page would make Hibernate
	// paginate in memory. Lines load in one batch (default_batch_fetch_size).
	Page<Order> findByCustomerId(Long customerId, Pageable pageable);

}
