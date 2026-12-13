package com.ecommerce.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class ProductTest {

	private final Category books = new Category(" Books ");

	@Test
	void newProductsAreActive() {
		Product product = new Product(" Clean Code ", "A book", new BigDecimal("32.99"), 5, null, books);

		assertThat(product.isActive()).isTrue();
		assertThat(product.getName()).isEqualTo("Clean Code");
		assertThat(books.getName()).isEqualTo("Books");
	}

	@Test
	void rejectsANegativePrice() {
		assertThatIllegalArgumentException()
			.isThrownBy(() -> new Product("Book", null, new BigDecimal("-0.01"), 1, null, books));
	}

	@Test
	void keepsPricesAtTwoDecimalPlacesWithoutRounding() {
		assertThat(new Product("Book", null, new BigDecimal("10.5"), 1, null, books).getPrice())
			.hasToString("10.50");
		assertThat(new Product("Book", null, new BigDecimal("10.500"), 1, null, books).getPrice())
			.hasToString("10.50");
		assertThatIllegalArgumentException()
			.isThrownBy(() -> new Product("Book", null, new BigDecimal("10.555"), 1, null, books));
	}

	@Test
	void rejectsNegativeStock() {
		assertThatIllegalArgumentException()
			.isThrownBy(() -> new Product("Book", null, BigDecimal.ONE, -1, null, books));
	}

	@Test
	void updateReplacesTheEditableFields() {
		Category other = new Category("Other");
		Product product = new Product("Book", null, BigDecimal.ONE, 1, null, books);

		product.update("New name", "New description", BigDecimal.TEN, 7, "https://example.com/a.png", other);

		assertThat(product).extracting(Product::getName, Product::getDescription, Product::getPrice,
				Product::getStock, Product::getImageUrl, Product::getCategory)
			.containsExactly("New name", "New description", new BigDecimal("10.00"), 7, "https://example.com/a.png", other);
	}

	@Test
	void canBeDeactivatedAndActivatedAgain() {
		Product product = new Product("Book", null, BigDecimal.ONE, 1, null, books);

		product.deactivate();
		assertThat(product.isActive()).isFalse();

		product.activate();
		assertThat(product.isActive()).isTrue();
	}

}
