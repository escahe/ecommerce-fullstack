package com.ecommerce.catalog.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.ecommerce.PersistenceTest;
import com.ecommerce.catalog.application.port.out.CategoryRepository;
import com.ecommerce.catalog.application.port.out.ProductRepository;
import com.ecommerce.catalog.domain.Category;
import com.ecommerce.catalog.domain.Product;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Many buyers race for the last units: each decrement runs in its own committed
 * transaction on its own connection, as concurrent requests would.
 */
@PersistenceTest
@Import({ ProductPersistenceAdapter.class, CategoryPersistenceAdapter.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class StockContentionTest {

	private static final int STOCK = 5;

	private static final int BUYERS = 16;

	@Autowired
	private ProductRepository products;

	@Autowired
	private CategoryRepository categories;

	@Autowired
	private TransactionTemplate transactions;

	@Autowired
	private JdbcTemplate jdbc;

	@AfterEach
	void cleanUp() {
		jdbc.update("delete from products");
		jdbc.update("delete from categories");
	}

	@Test
	void concurrentBuyersNeverOversell() throws Exception {
		Long productId = transactions.execute(status -> {
			Category category = categories.save(new Category("Limited"));
			return products.save(new Product("Last units", null, BigDecimal.TEN, STOCK, null, category)).getId();
		});

		CountDownLatch start = new CountDownLatch(1);
		List<Future<Boolean>> results = new ArrayList<>();
		try (ExecutorService pool = Executors.newFixedThreadPool(BUYERS)) {
			for (int i = 0; i < BUYERS; i++) {
				results.add(pool.submit(() -> {
					start.await();
					return transactions.execute(status -> products.decrementStock(productId, 1));
				}));
			}
			start.countDown();
		}

		long successful = 0;
		for (Future<Boolean> result : results) {
			if (result.get()) {
				successful++;
			}
		}
		assertThat(successful).isEqualTo(STOCK);
		assertThat(jdbc.queryForObject("select stock from products where id = ?", Integer.class, productId)).isZero();
	}

}
