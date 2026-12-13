package com.ecommerce.orders.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.ecommerce.IntegrationTest;
import com.ecommerce.TestData;
import com.ecommerce.catalog.domain.InsufficientStockException;
import com.ecommerce.orders.application.port.in.PlaceOrderUseCase;
import com.ecommerce.orders.application.port.in.PlaceOrderUseCase.PlaceOrderCommand;
import com.ecommerce.orders.application.port.in.PlaceOrderUseCase.PlacedOrder;
import com.ecommerce.orders.domain.OrderLines.Line;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Real concurrent requests against PostgreSQL: every call runs on its own thread,
 * with its own connection and transaction, released at the same moment.
 */
@IntegrationTest
class OrderConcurrencyIntegrationTest {

	private static final int THREADS = 16;

	@Autowired
	private PlaceOrderUseCase placeOrder;

	@Autowired
	private JdbcTemplate jdbc;

	private TestData data;

	private long category;

	@BeforeEach
	void setUp() {
		data = new TestData(jdbc);
		category = data.category();
	}

	@Test
	void concurrentOrdersForTheLastUnitsNeverOversell() throws Exception {
		long product = data.product(category, "Limited edition", "10.00", 5);
		List<UUID> buyers = new ArrayList<>();
		for (int i = 0; i < THREADS; i++) {
			buyers.add(data.customer());
		}

		List<Future<PlacedOrder>> results = runTogether(buyers.stream()
			.<Callable<PlacedOrder>>map(buyer -> () -> placeOrder
				.place(new PlaceOrderCommand(buyer, List.of(new Line(product, 1)), null)))
			.toList());

		int placed = 0;
		int outOfStock = 0;
		for (Future<PlacedOrder> result : results) {
			try {
				result.get();
				placed++;
			}
			catch (ExecutionException ex) {
				assertThat(ex.getCause()).isInstanceOf(InsufficientStockException.class);
				outOfStock++;
			}
		}
		assertThat(placed).isEqualTo(5);
		assertThat(outOfStock).isEqualTo(THREADS - 5);
		assertThat(data.stock(product)).isZero();
		assertThat(jdbc.queryForObject("select coalesce(sum(quantity), 0) from order_items where product_id = ?",
				Integer.class, product)).isEqualTo(5);
	}

	@Test
	void concurrentRequestsWithTheSameKeyCreateOneOrder() throws Exception {
		long product = data.product(category, "Popular", "25.00", 100);
		UUID customer = data.customer();
		String key = UUID.randomUUID().toString();
		Callable<PlacedOrder> request = () -> placeOrder
			.place(new PlaceOrderCommand(customer, List.of(new Line(product, 2)), key));

		List<Future<PlacedOrder>> results = runTogether(java.util.Collections.nCopies(THREADS, request));

		List<UUID> ids = new ArrayList<>();
		int created = 0;
		for (Future<PlacedOrder> result : results) {
			PlacedOrder placed = result.get();
			ids.add(placed.order().id());
			if (!placed.replayed()) {
				created++;
			}
		}
		assertThat(ids).hasSize(THREADS).containsOnly(ids.getFirst());
		assertThat(created).isEqualTo(1);
		assertThat(data.ordersOf(customer)).isEqualTo(1);
		assertThat(data.stock(product)).isEqualTo(98);
	}

	@Test
	void ordersWithTheSameProductsInOppositeOrderDoNotDeadlock() throws Exception {
		long a = data.product(category, "A", "1.00", 1000);
		long b = data.product(category, "B", "1.00", 1000);
		List<Callable<PlacedOrder>> requests = new ArrayList<>();
		for (int i = 0; i < THREADS; i++) {
			UUID buyer = data.customer();
			List<Line> lines = i % 2 == 0 ? List.of(new Line(a, 1), new Line(b, 1))
					: List.of(new Line(b, 1), new Line(a, 1));
			requests.add(() -> placeOrder.place(new PlaceOrderCommand(buyer, lines, null)));
		}

		for (Future<PlacedOrder> result : runTogether(requests)) {
			assertThat(result.get().replayed()).isFalse();
		}
		assertThat(data.stock(a)).isEqualTo(1000 - THREADS);
		assertThat(data.stock(b)).isEqualTo(1000 - THREADS);
	}

	private static <T> List<Future<T>> runTogether(List<Callable<T>> tasks) {
		CountDownLatch start = new CountDownLatch(1);
		List<Future<T>> results = new ArrayList<>();
		try (ExecutorService pool = Executors.newFixedThreadPool(tasks.size())) {
			for (Callable<T> task : tasks) {
				results.add(pool.submit(() -> {
					start.await();
					return task.call();
				}));
			}
			start.countDown();
		}
		return results;
	}

}
