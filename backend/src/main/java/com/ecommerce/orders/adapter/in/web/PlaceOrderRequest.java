package com.ecommerce.orders.adapter.in.web;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import com.ecommerce.orders.domain.OrderLines;
import com.ecommerce.orders.domain.OrderLines.Line;

/**
 * Body of {@code POST /api/orders}: products and quantities only. Prices, totals and
 * the customer are never taken from the client, and unknown fields are rejected.
 * Lines for the same product are merged.
 */
record PlaceOrderRequest(@NotEmpty @Size(max = OrderLines.MAX_LINES) List<@NotNull @Valid Item> items) {

	List<Line> lines() {
		return items.stream().map(item -> new Line(item.productId(), item.quantity())).toList();
	}

	record Item(@NotNull @Positive Long productId,
			@NotNull @Min(1) @Max(OrderLines.MAX_QUANTITY) Integer quantity) {
	}

}
