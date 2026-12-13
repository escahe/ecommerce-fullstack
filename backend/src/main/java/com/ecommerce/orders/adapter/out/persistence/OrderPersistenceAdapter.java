package com.ecommerce.orders.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;

import com.ecommerce.orders.application.port.out.OrderRepository;
import com.ecommerce.orders.domain.Order;
import com.ecommerce.shared.application.PageQuery;
import com.ecommerce.shared.application.PageResult;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

@Repository
class OrderPersistenceAdapter implements OrderRepository {

	private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

	private final SpringDataOrderRepository orders;

	OrderPersistenceAdapter(SpringDataOrderRepository orders) {
		this.orders = orders;
	}

	@Override
	public Order saveAndFlush(Order order) {
		return orders.saveAndFlush(order);
	}

	@Override
	public Optional<Order> findByPublicIdAndCustomer(UUID orderId, UUID customerId) {
		return orders.findByPublicIdAndCustomerPublicId(orderId, customerId);
	}

	@Override
	public Optional<Order> findByCustomerAndIdempotencyKey(UUID customerId, String idempotencyKey) {
		return orders.findByCustomerPublicIdAndIdempotencyKey(customerId, idempotencyKey);
	}

	@Override
	public PageResult<Order> findByCustomer(UUID customerId, PageQuery pageQuery) {
		Page<Order> page = orders.findByCustomerPublicId(customerId,
				PageRequest.of(pageQuery.page(), pageQuery.size(), NEWEST_FIRST));
		return new PageResult<>(page.getContent(), pageQuery.page(), pageQuery.size(), page.getTotalElements());
	}

}
