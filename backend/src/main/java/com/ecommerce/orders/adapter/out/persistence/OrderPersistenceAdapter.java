package com.ecommerce.orders.adapter.out.persistence;

import java.util.Optional;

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
	public Optional<Order> findByIdAndCustomerId(Long orderId, Long customerId) {
		return orders.findByIdAndCustomerId(orderId, customerId);
	}

	@Override
	public Optional<Order> findByCustomerIdAndIdempotencyKey(Long customerId, String idempotencyKey) {
		return orders.findByCustomerIdAndIdempotencyKey(customerId, idempotencyKey);
	}

	@Override
	public PageResult<Order> findByCustomerId(Long customerId, PageQuery pageQuery) {
		Page<Order> page = orders.findByCustomerId(customerId,
				PageRequest.of(pageQuery.page(), pageQuery.size(), NEWEST_FIRST));
		return new PageResult<>(page.getContent(), pageQuery.page(), pageQuery.size(), page.getTotalElements());
	}

}
