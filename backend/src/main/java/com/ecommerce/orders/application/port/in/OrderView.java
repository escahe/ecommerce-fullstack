package com.ecommerce.orders.application.port.in;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.ecommerce.orders.domain.Order;
import com.ecommerce.orders.domain.OrderItem;
import com.ecommerce.orders.domain.OrderStatus;

/** An order as the use cases return it: public id only, never the entity or internal keys. */
public record OrderView(UUID id, OrderStatus status, BigDecimal total, Instant createdAt, List<Item> items) {

	public OrderView {
		items = List.copyOf(items);
	}

	public static OrderView from(Order order) {
		return new OrderView(order.getPublicId(), order.getStatus(), order.getTotal(), order.getCreatedAt(),
				order.getItems().stream().map(Item::from).toList());
	}

	/** One line, with the name and unit price the product had when the order was placed. */
	public record Item(Long productId, String productName, BigDecimal unitPrice, int quantity, BigDecimal subtotal) {

		static Item from(OrderItem item) {
			// getId() on a lazy proxy does not load the product.
			return new Item(item.getProduct().getId(), item.getProductName(), item.getUnitPrice(), item.getQuantity(),
					item.getSubtotal());
		}

	}

}
