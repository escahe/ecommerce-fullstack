package com.ecommerce.catalog.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import com.ecommerce.PersistenceTest;
import com.ecommerce.catalog.application.port.out.CategoryRepository;
import com.ecommerce.catalog.application.port.out.ProductRepository;
import com.ecommerce.catalog.domain.Category;
import com.ecommerce.catalog.domain.Product;

import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

@PersistenceTest
@Import({ ProductPersistenceAdapter.class, CategoryPersistenceAdapter.class })
class CatalogPersistenceAdapterTest {

	@Autowired
	private ProductRepository products;

	@Autowired
	private CategoryRepository categories;

	@Autowired
	private TestEntityManager entityManager;

	@Autowired
	private JdbcTemplate jdbc;

	private Category books;

	@BeforeEach
	void setUp() {
		books = categories.save(new Category("Books"));
	}

	@Test
	void savesAProductAndLoadsItsCategoryLazily() {
		Product saved = products.save(new Product("Clean Code", "A book", new BigDecimal("32.99"), 5, null, books));
		entityManager.flush();
		entityManager.clear();

		Product found = products.findById(saved.getId()).orElseThrow();

		assertThat(found.getPrice()).isEqualByComparingTo("32.99");
		assertThat(found.getVersion()).isZero();
		assertThat(Hibernate.isInitialized(found.getCategory())).isFalse();
		assertThat(found.getCategory().getName()).isEqualTo("Books");
	}

	@Test
	void listsCategoriesByName() {
		categories.save(new Category("Electronics"));
		categories.save(new Category("Art"));

		assertThat(categories.findAllOrderedByName()).extracting(Category::getName)
			.containsExactly("Art", "Books", "Electronics");
		assertThat(categories.findById(books.getId())).contains(books);
	}

	@Test
	void decrementsStockWhenEnoughUnitsAreLeft() {
		Product product = persistedProduct(5);

		assertThat(products.decrementStock(product.getId(), 3)).isTrue();
		assertThat(products.decrementStock(product.getId(), 2)).isTrue();

		assertThat(stockOf(product)).isZero();
	}

	@Test
	void doesNotDecrementBelowZero() {
		Product product = persistedProduct(2);

		assertThat(products.decrementStock(product.getId(), 3)).isFalse();

		assertThat(stockOf(product)).isEqualTo(2);
	}

	@Test
	void doesNotSellAnInactiveProduct() {
		Product product = persistedProduct(5);
		product.deactivate();
		entityManager.flush();

		assertThat(products.decrementStock(product.getId(), 1)).isFalse();

		assertThat(stockOf(product)).isEqualTo(5);
	}

	@Test
	void reportsAnUnknownProductAsNotDecremented() {
		assertThat(products.decrementStock(Long.MAX_VALUE, 1)).isFalse();
	}

	@Test
	void rejectsANonPositiveQuantity() {
		Product product = persistedProduct(5);

		assertThatIllegalArgumentException().isThrownBy(() -> products.decrementStock(product.getId(), 0));
		assertThatIllegalArgumentException().isThrownBy(() -> products.decrementStock(product.getId(), -1));
	}

	@Test
	void aStaleAdminEditCannotOverwriteStockSoldMeanwhile() {
		Product product = persistedProduct(5);
		entityManager.clear();
		Product staleCopy = products.findById(product.getId()).orElseThrow();
		entityManager.detach(staleCopy);

		products.decrementStock(product.getId(), 2);
		staleCopy.update("Renamed", null, BigDecimal.TEN, 5, null, books);

		assertThatThrownBy(() -> {
			products.save(staleCopy);
			entityManager.flush();
		}).isInstanceOf(ObjectOptimisticLockingFailureException.class);
	}

	@Test
	void theDatabaseRejectsANegativePrice() {
		assertThatThrownBy(() -> insertProduct("-1.00", 1)).isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("ck_products_price_non_negative");
	}

	// A failed statement aborts the PostgreSQL transaction, so each check needs its own test.
	@Test
	void theDatabaseRejectsNegativeStock() {
		assertThatThrownBy(() -> insertProduct("1.00", -1)).isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("ck_products_stock_non_negative");
	}

	@Test
	void theDatabaseRejectsADuplicateCategoryName() {
		assertThatThrownBy(() -> categories.save(new Category("Books")))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("uk_categories_name");
	}

	private Product persistedProduct(int stock) {
		Product product = products.save(new Product("Clean Code", null, new BigDecimal("32.99"), stock, null, books));
		entityManager.flush();
		return product;
	}

	private int stockOf(Product product) {
		return jdbc.queryForObject("select stock from products where id = ?", Integer.class, product.getId());
	}

	private void insertProduct(String price, int stock) {
		jdbc.update("""
				insert into products (name, price, stock, category_id, created_at, updated_at)
				values ('Invalid', %s, %d, %d, now(), now())
				""".formatted(price, stock, books.getId()));
	}

}
