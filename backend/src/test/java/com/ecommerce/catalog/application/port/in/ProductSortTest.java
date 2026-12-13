package com.ecommerce.catalog.application.port.in;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.math.BigDecimal;

import com.ecommerce.catalog.application.port.in.ProductSort.Direction;
import com.ecommerce.catalog.application.port.in.ProductSort.Field;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class ProductSortTest {

	@ParameterizedTest
	@CsvSource({ "name, NAME, ASC", "name;desc, NAME, DESC", "price, PRICE, ASC", "price;asc, PRICE, ASC",
			"price;desc, PRICE, DESC", "createdAt;desc, CREATED_AT, DESC" })
	void parsesTheAllowedFieldsAndDirections(String value, Field field, Direction direction) {
		assertThat(ProductSort.parse(value.replace(';', ','))).isEqualTo(new ProductSort(field, direction));
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = "  ")
	void defaultsToNameAscending(String value) {
		assertThat(ProductSort.parse(value)).isEqualTo(ProductSort.DEFAULT);
	}

	@ParameterizedTest
	@ValueSource(strings = { "stock", "passwordHash", "name,up", "name;drop table products", "price,desc,id",
			"NAME", "id" })
	void rejectsAnythingOutsideTheAllowList(String value) {
		assertThatIllegalArgumentException().isThrownBy(() -> ProductSort.parse(value));
	}

	@Test
	void fieldsHaveTheirApiNames() {
		assertThat(Field.CREATED_AT.apiName()).isEqualTo("createdAt");
	}

	@Test
	void searchCriteriaIgnoreABlankNameAndTrimTheRest() {
		assertThat(new ProductSearchCriteria("  ", null, null, null).name()).isNull();
		assertThat(new ProductSearchCriteria("  book ", null, null, null).name()).isEqualTo("book");
		assertThat(ProductSearchCriteria.none()).isEqualTo(new ProductSearchCriteria(null, null, null, null));
	}

	@Test
	void searchCriteriaRejectAnInvertedPriceRange() {
		assertThatIllegalArgumentException()
			.isThrownBy(() -> new ProductSearchCriteria(null, null, BigDecimal.TEN, BigDecimal.ONE));
		assertThat(new ProductSearchCriteria(null, null, BigDecimal.ONE, BigDecimal.ONE).minPrice())
			.isEqualTo(BigDecimal.ONE);
	}

}
