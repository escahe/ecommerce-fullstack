package com.ecommerce.orders.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import com.ecommerce.catalog.domain.Category;
import com.ecommerce.catalog.domain.Product;
import com.ecommerce.identity.domain.Customer;

import org.junit.jupiter.api.Test;

class OrderTest {

	private final Customer customer = new Customer("jane@example.com", "hash", "Jane");

	private final Category books = new Category("Books");

	private final Product cleanCode = new Product("Clean Code", null, new BigDecimal("32.99"), 10, null, books);

	private final Product ddd = new Product("DDD", null, new BigDecimal("54.20"), 10, null, books);

	@Test
	void aNewOrderIsPlacedAndEmpty() {
		Order order = Order.place(customer);

		assertThat(order.getStatus()).isEqualTo(OrderStatus.PLACED);
		assertThat(order.getTotal()).isEqualByComparingTo("0.00");
		assertThat(order.getItems()).isEmpty();
		assertThat(order.getCustomer()).isSameAs(customer);
		assertThat(order.getIdempotencyKey()).isNull();
	}

	@Test
	void computesLineSubtotalsAndTheTotal() {
		Order order = Order.place(customer);

		order.addItem(cleanCode, 2);
		order.addItem(ddd, 1);

		assertThat(order.getItems()).extracting(OrderItem::getSubtotal)
			.usingElementComparator(BigDecimal::compareTo)
			.containsExactly(new BigDecimal("65.98"), new BigDecimal("54.20"));
		assertThat(order.getTotal()).isEqualTo(new BigDecimal("120.18"));
	}

	@Test
	void mergesLinesOfTheSameProduct() {
		Order order = Order.place(customer);

		order.addItem(cleanCode, 1);
		order.addItem(cleanCode, 2);

		assertThat(order.getItems()).singleElement()
			.satisfies(item -> assertThat(item.getQuantity()).isEqualTo(3));
		assertThat(order.getTotal()).isEqualTo(new BigDecimal("98.97"));
	}

	@Test
	void keepsASnapshotOfNameAndPrice() {
		Order order = Order.place(customer);
		order.addItem(cleanCode, 1);

		cleanCode.update("Clean Code, 2nd edition", null, new BigDecimal("99.00"), 10, null, books);

		OrderItem item = order.getItems().getFirst();
		assertThat(item.getProductName()).isEqualTo("Clean Code");
		assertThat(item.getUnitPrice()).isEqualTo(new BigDecimal("32.99"));
		assertThat(item.getProduct()).isSameAs(cleanCode);
		assertThat(item.getOrder()).isSameAs(order);
	}

	@Test
	void rejectsNonPositiveQuantities() {
		Order order = Order.place(customer);

		assertThatIllegalArgumentException().isThrownBy(() -> order.addItem(cleanCode, 0));
		order.addItem(cleanCode, 1);
		assertThatIllegalArgumentException().isThrownBy(() -> order.addItem(cleanCode, -1));
	}

	@Test
	void theItemListCannotBeModifiedFromOutside() {
		Order order = Order.place(customer);

		assertThatThrownBy(() -> order.getItems().clear()).isInstanceOf(UnsupportedOperationException.class);
	}

	@Test
	void matchesOnlyTheRequestThatCreatedIt() {
		Order withKey = Order.place(customer, "key-1", "hash-a");

		assertThat(withKey.getIdempotencyKey()).isEqualTo("key-1");
		assertThat(withKey.getRequestHash()).isEqualTo("hash-a");
		assertThat(withKey.matchesRequest("hash-a")).isTrue();
		assertThat(withKey.matchesRequest("hash-b")).isFalse();
		assertThat(Order.place(customer).matchesRequest("hash-a")).isFalse();
	}

	@Test
	void anIdempotencyKeyNeedsARequestHash() {
		assertThatThrownBy(() -> Order.place(customer, "key-1", null)).isInstanceOf(NullPointerException.class);
		assertThatThrownBy(() -> Order.place(customer, null, "hash")).isInstanceOf(NullPointerException.class);
	}

}
