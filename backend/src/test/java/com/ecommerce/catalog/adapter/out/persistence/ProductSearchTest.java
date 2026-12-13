package com.ecommerce.catalog.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import com.ecommerce.PersistenceTest;
import com.ecommerce.catalog.application.port.in.ProductSearchCriteria;
import com.ecommerce.catalog.application.port.in.ProductSort;
import com.ecommerce.catalog.application.port.in.ProductSort.Direction;
import com.ecommerce.catalog.application.port.in.ProductSort.Field;
import com.ecommerce.catalog.application.port.out.CategoryRepository;
import com.ecommerce.catalog.application.port.out.ProductRepository;
import com.ecommerce.catalog.domain.Category;
import com.ecommerce.catalog.domain.Product;
import com.ecommerce.shared.application.PageQuery;
import com.ecommerce.shared.application.PageResult;

import org.hibernate.Hibernate;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

/** The catalog search against PostgreSQL: each filter, their combinations, sorting, paging and N+1. */
@PersistenceTest
@Import({ ProductPersistenceAdapter.class, CategoryPersistenceAdapter.class })
class ProductSearchTest {

	private static final PageQuery FIRST_PAGE = new PageQuery(0, 20);

	@Autowired
	private ProductRepository products;

	@Autowired
	private CategoryRepository categories;

	@Autowired
	private TestEntityManager entityManager;

	private Category books;

	private Category kitchen;

	@BeforeEach
	void setUp() {
		books = categories.save(new Category("Books"));
		kitchen = categories.save(new Category("Kitchen"));
		product("Clean Code", "32.99", books);
		product("Clean Architecture", "29.50", books);
		product("Refactoring", "45.00", books);
		product("Chef's Knife", "59.00", kitchen);
		product("Cleaning Cloth", "4.99", kitchen);
		product("Discount_50% Mug", "9.99", kitchen);
		Product retired = product("Clean Code (1st edition)", "10.00", books);
		retired.deactivate();
		entityManager.flush();
		entityManager.clear();
	}

	@Test
	void withoutFiltersReturnsEveryActiveProductByName() {
		assertThat(names(ProductSearchCriteria.none())).containsExactly("Chef's Knife", "Clean Architecture",
				"Clean Code", "Cleaning Cloth", "Discount_50% Mug", "Refactoring");
	}

	@Test
	void filtersByPartOfTheNameIgnoringCase() {
		assertThat(names(criteria("CLEAN", null, null, null))).containsExactly("Clean Architecture", "Clean Code",
				"Cleaning Cloth");
	}

	@Test
	void filtersByCategory() {
		assertThat(names(criteria(null, kitchen.getId(), null, null))).containsExactly("Chef's Knife",
				"Cleaning Cloth", "Discount_50% Mug");
	}

	@Test
	void filtersByAnInclusivePriceRange() {
		assertThat(names(criteria(null, null, "29.50", "45.00"))).containsExactly("Clean Architecture", "Clean Code",
				"Refactoring");
		assertThat(names(criteria(null, null, "45.00", null))).containsExactly("Chef's Knife", "Refactoring");
		assertThat(names(criteria(null, null, null, "9.99"))).containsExactly("Cleaning Cloth", "Discount_50% Mug");
	}

	@Test
	void combinesEveryFilter() {
		assertThat(names(criteria("clean", books.getId(), "30", "40"))).containsExactly("Clean Code");
		assertThat(names(criteria("clean", kitchen.getId(), null, "5"))).containsExactly("Cleaning Cloth");
		assertThat(names(criteria("clean", kitchen.getId(), "5", null))).isEmpty();
	}

	@Test
	void neverReturnsInactiveProducts() {
		assertThat(names(criteria("1st edition", null, null, null))).isEmpty();
	}

	@Test
	void wildcardsInTheNameAreMatchedLiterally() {
		assertThat(names(criteria("%", null, null, null))).containsExactly("Discount_50% Mug");
		assertThat(names(criteria("_", null, null, null))).containsExactly("Discount_50% Mug");
		assertThat(names(criteria("t_5", null, null, null))).containsExactly("Discount_50% Mug");
		assertThat(names(criteria("c%e", null, null, null))).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "' or '1'='1", "clean'; drop table products; --", "\\", "clean\\" })
	void injectionPayloadsAreJustTextThatMatchesNothing(String payload) {
		assertThat(names(criteria(payload, null, null, null))).isEmpty();
		assertThat(names(ProductSearchCriteria.none())).hasSize(6);
	}

	@Test
	void sortsByPriceAndByNewestInEitherDirection() {
		assertThat(names(ProductSearchCriteria.none(), new ProductSort(Field.PRICE, Direction.ASC)))
			.startsWith("Cleaning Cloth", "Discount_50% Mug", "Clean Architecture");
		assertThat(names(ProductSearchCriteria.none(), new ProductSort(Field.PRICE, Direction.DESC)))
			.startsWith("Chef's Knife", "Refactoring");
		assertThat(names(ProductSearchCriteria.none(), new ProductSort(Field.CREATED_AT, Direction.DESC)))
			.startsWith("Discount_50% Mug", "Cleaning Cloth");
		assertThat(names(ProductSearchCriteria.none(), new ProductSort(Field.NAME, Direction.DESC)))
			.startsWith("Refactoring");
	}

	@Test
	void pagesAreBoundedAndCountTheWholeResult() {
		PageResult<Product> second = products.search(ProductSearchCriteria.none(), new PageQuery(1, 4),
				ProductSort.DEFAULT);

		assertThat(second.content()).extracting(Product::getName).containsExactly("Discount_50% Mug", "Refactoring");
		assertThat(second.totalElements()).isEqualTo(6);
		assertThat(second.totalPages()).isEqualTo(2);
	}

	@Test
	void aPageAndItsCategoriesLoadWithoutNPlusOne() {
		Statistics statistics = statistics();

		PageResult<Product> page = products.search(ProductSearchCriteria.none(), new PageQuery(0, 4),
				ProductSort.DEFAULT);
		page.content().forEach(product -> product.getCategory().getName());

		assertThat(page.content()).allSatisfy(product -> assertThat(Hibernate.isInitialized(product.getCategory())).isTrue());
		// The page with its categories in one statement, plus the count.
		assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
	}

	@Test
	void findByIdWithCategoryLoadsBothInOneStatement() {
		Long id = products.search(criteria("Refactoring", null, null, null), FIRST_PAGE, ProductSort.DEFAULT)
			.content()
			.getFirst()
			.getId();
		entityManager.clear();
		Statistics statistics = statistics();

		Product found = products.findByIdWithCategory(id).orElseThrow();

		assertThat(found.getCategory().getName()).isEqualTo("Books");
		assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
	}

	@Test
	void saveAndFlushIncrementsTheVersion() {
		Product product = products.findById(
				products.search(criteria("Refactoring", null, null, null), FIRST_PAGE, ProductSort.DEFAULT)
					.content()
					.getFirst()
					.getId())
			.orElseThrow();

		product.update("Refactoring (2nd edition)", null, new BigDecimal("47.00"), 3, null, books);

		assertThat(products.saveAndFlush(product).getVersion()).isEqualTo(1);
	}

	private List<String> names(ProductSearchCriteria criteria) {
		return names(criteria, ProductSort.DEFAULT);
	}

	private List<String> names(ProductSearchCriteria criteria, ProductSort sort) {
		return products.search(criteria, FIRST_PAGE, sort).content().stream().map(Product::getName).toList();
	}

	private static ProductSearchCriteria criteria(String name, Long categoryId, String minPrice, String maxPrice) {
		return new ProductSearchCriteria(name, categoryId, minPrice == null ? null : new BigDecimal(minPrice),
				maxPrice == null ? null : new BigDecimal(maxPrice));
	}

	private Product product(String name, String price, Category category) {
		Product product = products.save(new Product(name, null, new BigDecimal(price), 10, null, category));
		// Distinct creation times for the "newest" sort.
		entityManager.flush();
		try {
			Thread.sleep(2);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
		return product;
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
