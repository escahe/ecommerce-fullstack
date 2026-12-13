package com.ecommerce.orders.adapter.in.web;

import java.net.URI;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

import com.ecommerce.orders.application.port.in.OrderHistoryQuery;
import com.ecommerce.orders.application.port.in.PlaceOrderUseCase;
import com.ecommerce.orders.application.port.in.PlaceOrderUseCase.PlaceOrderCommand;
import com.ecommerce.orders.application.port.in.PlaceOrderUseCase.PlacedOrder;
import com.ecommerce.shared.application.PageQuery;
import com.ecommerce.shared.security.CurrentUserId;
import com.ecommerce.shared.web.PageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Customers' orders. The customer is always the one in the access token; the
 * role is checked by the URL rules in {@code SecurityConfig} and again here.
 */
@RestController
@RequestMapping("/api/orders")
@Tag(name = "Orders")
@PreAuthorize("hasRole('CUSTOMER')")
class OrderController {

	static final String IDEMPOTENCY_KEY = "Idempotency-Key";

	/** Set on a 200 that returns the order an earlier request with the same key created. */
	static final String REPLAYED = "Idempotent-Replayed";

	static final String KEY_PATTERN = "^[A-Za-z0-9_-]{1,64}$";

	private final PlaceOrderUseCase placeOrder;

	private final OrderHistoryQuery history;

	OrderController(PlaceOrderUseCase placeOrder, OrderHistoryQuery history) {
		this.placeOrder = placeOrder;
		this.history = history;
	}

	@PostMapping
	@Operation(summary = "Place an order",
			description = "Prices and the total are computed on the server. Send a new Idempotency-Key per checkout "
					+ "attempt: a retry with the same key and items returns the first order (200, "
					+ "Idempotent-Replayed: true); the same key with other items is a 409. "
					+ "409 if a product has not enough stock; 422 if a product does not exist or is inactive.")
	ResponseEntity<OrderResponse> place(@CurrentUserId UUID customerId,
			@Parameter(description = "1 to 64 letters, digits, '-' or '_'; a UUID is a good choice") @RequestHeader(
					name = IDEMPOTENCY_KEY, required = false) @Pattern(regexp = KEY_PATTERN,
							message = "must be 1 to 64 letters, digits, '-' or '_'") String idempotencyKey,
			@Valid @RequestBody PlaceOrderRequest request) {
		PlacedOrder placed = placeOrder.place(new PlaceOrderCommand(customerId, request.lines(), idempotencyKey));
		OrderResponse body = OrderResponse.from(placed.order());
		if (placed.replayed()) {
			return ResponseEntity.ok().header(REPLAYED, "true").body(body);
		}
		return ResponseEntity.created(URI.create("/api/orders/" + body.id())).body(body);
	}

	@GetMapping
	@Operation(summary = "The signed-in customer's orders, newest first")
	PageResponse<OrderResponse> list(@CurrentUserId UUID customerId,
			@RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(PageQuery.MAX_SIZE) int size) {
		return PageResponse.from(history.listOrders(customerId, new PageQuery(page, size)), OrderResponse::from);
	}

	@GetMapping("/{id}")
	@Operation(summary = "One of the signed-in customer's orders", description = "404 for another customer's order.")
	OrderResponse get(@CurrentUserId UUID customerId, @PathVariable UUID id) {
		return OrderResponse.from(history.getOrder(customerId, id));
	}

}
