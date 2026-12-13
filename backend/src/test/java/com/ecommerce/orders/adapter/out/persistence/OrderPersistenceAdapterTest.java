package com.ecommerce.orders.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import com.ecommerce.PersistenceTest;
import com.ecommerce.catalog.domain.Category;
import com.ecommerce.catalog.domain.Product;
import com.ecommerce.identity.domain.Customer;
import com.ecommerce.orders.application.port.out.OrderRepository;
import com.ecommerce.orders.domain.Order;
import com.ecommerce.orders.domain.OrderItem;
import com.ecommerce.shared.application.PageQuery;
import com.ecommerce.shared.application.PageResult;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@PersistenceTest
@Import(OrderPersistenceAdapter.class)
class OrderPersistenceAdapterTest {

	@Autowired
	private OrderRepository orders;

	@Autowired
	private TestEntityManager entityManager;

	@Autowired
	private JdbcTemplate jdbc;

	private Customer jane;

	private Customer john;

	private Product cleanCode;

	private Product ddd;

	@BeforeEach
	void setUp() {
		jane = entityManager.persist(new Customer("jane@example.com", "hash", "Jane"));
		john = entityManager.persist(new Customer("john@example.com", "hash", "John"));
		Category books = entityManager.persist(new Category("Books"));
		cleanCode = entityManager.persist(new Product("Clean Code", null, new BigDecimal("32.99"), 10, null, books));
		ddd = entityManager.persist(new Product("DDD", null, new BigDecimal("54.20"), 10, null, books));
		entityManager.flush();
	}

	@Test
	void savesTheOrderWithItsLines() {
		Order saved = orders.saveAndFlush(orderOf(jane, 2, 1));
		entityManager.clear();

		Order found = orders.findByPublicIdAndCustomer(saved.getPublicId(), jane.getPublicId()).orElseThrow();

		assertThat(found.getTotal()).isEqualByComparingTo("120.18");
		assertThat(found.getItems()).extracting(OrderItem::getProductName, OrderItem::getQuantity)
			.containsExactly(tuple("Clean Code", 2),
					tuple("DDD", 1));
		assertThat(found.getItems().getFirst().getProduct().getId()).isEqualTo(cleanCode.getId());
	}

	@Test
	void anotherCustomersOrderIsNotFound() {
		Order janesOrder = orders.saveAndFlush(orderOf(jane, 1, 0));

		assertThat(orders.findByPublicIdAndCustomer(janesOrder.getPublicId(), john.getPublicId())).isEmpty();
	}

	@Test
	void orderDetailLoadsTheLinesInTheSameQuery() {
		Order saved = orders.saveAndFlush(orderOf(jane, 2, 1));
		entityManager.clear();
		Statistics statistics = statistics();

		Order found = orders.findByPublicIdAndCustomer(saved.getPublicId(), jane.getPublicId()).orElseThrow();
		found.getItems().forEach(item -> item.getProduct().getId());

		assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
	}

	@Test
	void historyIsNewestFirstAndPaginated() {
		Order first = orders.saveAndFlush(orderOf(jane, 1, 0));
		Order second = orders.saveAndFlush(orderOf(jane, 0, 1));
		Order third = orders.saveAndFlush(orderOf(jane, 1, 1));
		orders.saveAndFlush(orderOf(john, 1, 0));

		PageResult<Order> firstPage = orders.findByCustomer(jane.getPublicId(), new PageQuery(0, 2));
		PageResult<Order> secondPage = orders.findByCustomer(jane.getPublicId(), new PageQuery(1, 2));

		assertThat(firstPage.content()).containsExactly(third, second);
		assertThat(secondPage.content()).containsExactly(first);
		assertThat(firstPage.totalElements()).isEqualTo(3);
		assertThat(firstPage.totalPages()).isEqualTo(2);
	}

	@Test
	void historyDoesNotRunOneQueryPerOrder() {
		for (int i = 0; i < 10; i++) {
			orders.saveAndFlush(orderOf(jane, 1, 1));
		}
		entityManager.clear();
		Statistics statistics = statistics();

		PageResult<Order> page = orders.findByCustomer(jane.getPublicId(), new PageQuery(0, 10));
		page.content().forEach(order -> order.getItems().forEach(OrderItem::getSubtotal));

		// Page query + count query + one batch for the lines of every order on the page.
		assertThat(page.content()).hasSize(10);
		assertThat(statistics.getPrepareStatementCount()).isEqualTo(3);
	}

	@Test
	void findsAnOrderByItsIdempotencyKeyForThatCustomerOnly() {
		Order saved = orders.saveAndFlush(orderWithKey(jane, "key-1", "hash-a"));

		assertThat(orders.findByCustomerAndIdempotencyKey(jane.getPublicId(), "key-1")).contains(saved);
		assertThat(orders.findByCustomerAndIdempotencyKey(john.getPublicId(), "key-1")).isEmpty();
	}

	@Test
	void theSameKeyCannotCreateTwoOrdersForOneCustomer() {
		orders.saveAndFlush(orderWithKey(jane, "key-1", "hash-a"));

		assertThatThrownBy(() -> orders.saveAndFlush(orderWithKey(jane, "key-1", "hash-a")))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasStackTraceContaining("uk_orders_customer_idempotency_key");
	}

	@Test
	void differentCustomersMayUseTheSameKeyAndOrdersWithoutAKeyNeverCollide() {
		orders.saveAndFlush(orderWithKey(jane, "key-1", "hash-a"));
		orders.saveAndFlush(orderWithKey(john, "key-1", "hash-a"));
		orders.saveAndFlush(orderOf(jane, 1, 0));
		orders.saveAndFlush(orderOf(jane, 1, 0));

		assertThat(jdbc.queryForObject("select count(*) from orders", Long.class)).isEqualTo(4);
	}

	@Test
	void theDatabaseRejectsALineWhoseSubtotalDoesNotMatch() {
		Order order = orders.saveAndFlush(orderOf(jane, 1, 0));

		assertThatThrownBy(() -> jdbc.update("""
				insert into order_items (order_id, product_id, product_name, unit_price, quantity, subtotal,
				                         created_at, updated_at)
				values (?, ?, 'DDD', 54.20, 2, 1.00, now(), now())
				""", order.getId(), ddd.getId()))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("ck_order_items_subtotal");
	}

	private Order orderOf(Customer customer, int cleanCodeUnits, int dddUnits) {
		return addLines(Order.place(customer), cleanCodeUnits, dddUnits);
	}

	private Order orderWithKey(Customer customer, String key, String requestHash) {
		return addLines(Order.place(customer, key, requestHash), 1, 0);
	}

	private Order addLines(Order order, int cleanCodeUnits, int dddUnits) {
		if (cleanCodeUnits > 0) {
			order.addItem(cleanCode, cleanCodeUnits);
		}
		if (dddUnits > 0) {
			order.addItem(ddd, dddUnits);
		}
		return order;
	}

	private Statistics statistics() {
		Statistics statistics = entityManager.getEntityManager()
			.getEntityManagerFactory()
			.unwrap(SessionFactory.class)
			.getStatistics();
		statistics.clear();
		return statistics;
	}

}
