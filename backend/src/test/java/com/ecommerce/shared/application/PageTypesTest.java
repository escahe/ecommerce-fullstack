package com.ecommerce.shared.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PageTypesTest {

	@Test
	void acceptsSizesUpToTheMaximum() {
		assertThat(new PageQuery(0, 1).size()).isEqualTo(1);
		assertThat(new PageQuery(3, PageQuery.MAX_SIZE).size()).isEqualTo(100);
	}

	@ParameterizedTest
	@ValueSource(ints = { 0, -1, 101, Integer.MAX_VALUE })
	void rejectsUnboundedOrEmptyPages(int size) {
		assertThatIllegalArgumentException().isThrownBy(() -> new PageQuery(0, size));
	}

	@Test
	void rejectsNegativePageNumbers() {
		assertThatIllegalArgumentException().isThrownBy(() -> new PageQuery(-1, 10));
	}

	@Test
	void computesTotalPagesRoundingUp() {
		assertThat(new PageResult<>(List.of(), 0, 10, 0).totalPages()).isZero();
		assertThat(new PageResult<>(List.of(), 0, 10, 10).totalPages()).isEqualTo(1);
		assertThat(new PageResult<>(List.of(), 0, 10, 11).totalPages()).isEqualTo(2);
	}

	@Test
	void mapsContentAndKeepsPaging() {
		PageResult<String> mapped = new PageResult<>(List.of(1, 2), 1, 2, 5).map(n -> "#" + n);

		assertThat(mapped.content()).containsExactly("#1", "#2");
		assertThat(mapped).extracting(PageResult::page, PageResult::size, PageResult::totalElements)
			.containsExactly(1, 2, 5L);
	}

}
