package com.ecommerce.orders.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.ecommerce.catalog.domain.Category;
import com.ecommerce.catalog.domain.Product;
import com.ecommerce.identity.domain.Customer;
import com.ecommerce.orders.application.port.in.OrderView;
import com.ecommerce.orders.application.port.out.OrderRepository;
import com.ecommerce.orders.domain.Order;
import com.ecommerce.orders.domain.OrderStatus;
import com.ecommerce.shared.application.PageQuery;
import com.ecommerce.shared.application.PageResult;
import com.ecommerce.shared.domain.ResourceNotFoundException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderHistoryServiceTest {

	private static final UUID CUSTOMER_ID = UUID.randomUUID();

	@Mock
	private OrderRepository orders;

	@Test
	void listsTheCustomersOrdersAsViews() {
		Order order = order();
		PageQuery page = new PageQuery(0, 20);
		given(orders.findByCustomer(CUSTOMER_ID, page)).willReturn(new PageResult<>(List.of(order), 0, 20, 1));

		PageResult<OrderView> result = new OrderHistoryService(orders).listOrders(CUSTOMER_ID, page);

		assertThat(result.content()).singleElement().satisfies(view -> {
			assertThat(view.id()).isEqualTo(order.getPublicId());
			assertThat(view.status()).isEqualTo(OrderStatus.PLACED);
			assertThat(view.total()).isEqualByComparingTo("20.00");
			assertThat(view.items()).singleElement()
				.satisfies(item -> assertThat(item.unitPrice()).isEqualByComparingTo("10.00"));
		});
	}

	@Test
	void anOrderOfSomeoneElseIsNotFound() {
		UUID orderId = UUID.randomUUID();
		given(orders.findByPublicIdAndCustomer(orderId, CUSTOMER_ID)).willReturn(Optional.empty());

		assertThatThrownBy(() -> new OrderHistoryService(orders).getOrder(CUSTOMER_ID, orderId))
			.isInstanceOf(ResourceNotFoundException.class)
			.hasMessage("Order %s was not found.".formatted(orderId));
	}

	@Test
	void returnsTheCustomersOwnOrder() {
		Order order = order();
		given(orders.findByPublicIdAndCustomer(order.getPublicId(), CUSTOMER_ID)).willReturn(Optional.of(order));

		assertThat(new OrderHistoryService(orders).getOrder(CUSTOMER_ID, order.getPublicId()).id())
			.isEqualTo(order.getPublicId());
	}

	private static Order order() {
		Order order = Order.place(new Customer("jane@example.com", "hash", "Jane"));
		order.addItem(new Product("Book", null, BigDecimal.TEN, 5, null, new Category("Books")), 2);
		return order;
	}

}
