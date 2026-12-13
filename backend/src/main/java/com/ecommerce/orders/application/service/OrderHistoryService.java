package com.ecommerce.orders.application.service;

import java.util.UUID;

import com.ecommerce.orders.application.port.in.OrderHistoryQuery;
import com.ecommerce.orders.application.port.in.OrderView;
import com.ecommerce.orders.application.port.out.OrderRepository;
import com.ecommerce.shared.application.PageQuery;
import com.ecommerce.shared.application.PageResult;
import com.ecommerce.shared.domain.ResourceNotFoundException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class OrderHistoryService implements OrderHistoryQuery {

	private final OrderRepository orders;

	OrderHistoryService(OrderRepository orders) {
		this.orders = orders;
	}

	@Override
	@Transactional(readOnly = true)
	public PageResult<OrderView> listOrders(UUID customerId, PageQuery page) {
		return orders.findByCustomer(customerId, page).map(OrderView::from);
	}

	@Override
	@Transactional(readOnly = true)
	public OrderView getOrder(UUID customerId, UUID orderId) {
		return orders.findByPublicIdAndCustomer(orderId, customerId)
			.map(OrderView::from)
			.orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
	}

}
