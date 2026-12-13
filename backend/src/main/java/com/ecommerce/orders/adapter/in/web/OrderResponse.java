package com.ecommerce.orders.adapter.in.web;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.ecommerce.orders.application.port.in.OrderView;

/**
 * @param id the order's public id
 * @param items each line with the product name and unit price at purchase time
 */
record OrderResponse(UUID id, String status, BigDecimal total, Instant createdAt, List<Item> items) {

	static OrderResponse from(OrderView order) {
		return new OrderResponse(order.id(), order.status().name(), order.total(), order.createdAt(),
				order.items()
					.stream()
					.map(item -> new Item(item.productId(), item.productName(), item.unitPrice(), item.quantity(),
							item.subtotal()))
					.toList());
	}

	record Item(Long productId, String productName, BigDecimal unitPrice, int quantity, BigDecimal subtotal) {
	}

}
