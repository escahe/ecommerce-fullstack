package com.ecommerce.orders.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;

import com.ecommerce.orders.domain.Order;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/** Queries filter on the customer's public id through a join on the primary key; the customer is not loaded. */
interface SpringDataOrderRepository extends JpaRepository<Order, Long> {

	/** Order detail: lines fetched in the same query. */
	@EntityGraph(attributePaths = "items")
	Optional<Order> findByPublicIdAndCustomerPublicId(UUID publicId, UUID customerPublicId);

	@EntityGraph(attributePaths = "items")
	Optional<Order> findByCustomerPublicIdAndIdempotencyKey(UUID customerPublicId, String idempotencyKey);

	// No fetch join here: fetching a collection with a page would make Hibernate
	// paginate in memory. Lines load in one batch (default_batch_fetch_size).
	Page<Order> findByCustomerPublicId(UUID customerPublicId, Pageable pageable);

}
