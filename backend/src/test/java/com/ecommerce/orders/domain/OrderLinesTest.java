package com.ecommerce.orders.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.stream.IntStream;

import com.ecommerce.orders.domain.OrderLines.Line;
import com.ecommerce.shared.domain.BusinessRuleException;

import org.junit.jupiter.api.Test;

class OrderLinesTest {

	@Test
	void mergesLinesOfTheSameProductAndSortsByProductId() {
		OrderLines lines = OrderLines.of(List.of(new Line(9L, 1), new Line(3L, 2), new Line(9L, 4)));

		assertThat(lines.quantities()).containsExactly(org.assertj.core.api.Assertions.entry(3L, 2),
				org.assertj.core.api.Assertions.entry(9L, 5));
	}

	@Test
	void theHashDependsOnWhatIsOrderedNotOnHowTheLinesAreWritten() {
		OrderLines one = OrderLines.of(List.of(new Line(3L, 2), new Line(9L, 5)));
		OrderLines other = OrderLines.of(List.of(new Line(9L, 1), new Line(3L, 2), new Line(9L, 4)));
		OrderLines different = OrderLines.of(List.of(new Line(3L, 2), new Line(9L, 4)));

		assertThat(one.hash()).isEqualTo(other.hash()).hasSize(128).matches("[0-9a-f]+");
		assertThat(one.hash()).isNotEqualTo(different.hash());
		assertThat(one).isEqualTo(other).hasSameHashCodeAs(other).isNotEqualTo(different);
		assertThat(one).hasToString("OrderLines{3=2, 9=5}");
	}

	@Test
	void anOrderNeedsAtLeastOneLine() {
		assertThatThrownBy(() -> OrderLines.of(List.of())).isInstanceOf(BusinessRuleException.class);
		assertThatThrownBy(() -> OrderLines.of(null)).isInstanceOf(BusinessRuleException.class);
	}

	@Test
	void atMostFiftyProducts() {
		List<Line> fifty = IntStream.rangeClosed(1, 50).mapToObj(id -> new Line((long) id, 1)).toList();
		List<Line> fiftyOne = IntStream.rangeClosed(1, 51).mapToObj(id -> new Line((long) id, 1)).toList();

		assertThat(OrderLines.of(fifty).quantities()).hasSize(50);
		assertThatThrownBy(() -> OrderLines.of(fiftyOne)).isInstanceOf(BusinessRuleException.class)
			.hasMessage("An order can contain at most 50 products.");
	}

	@Test
	void atMostOneHundredUnitsOfAProductEvenWhenSplitAcrossLines() {
		assertThat(OrderLines.of(List.of(new Line(1L, 60), new Line(1L, 40))).quantities()).containsValue(100);
		assertThatThrownBy(() -> OrderLines.of(List.of(new Line(1L, 60), new Line(1L, 41))))
			.isInstanceOf(BusinessRuleException.class)
			.hasMessage("At most 100 units of product 1 can be ordered at once.");
	}

	@Test
	void aLineNeedsAProductAndAPositiveQuantity() {
		assertThatIllegalArgumentException().isThrownBy(() -> new Line(null, 1));
		assertThatIllegalArgumentException().isThrownBy(() -> new Line(0L, 1));
		assertThatIllegalArgumentException().isThrownBy(() -> new Line(1L, 0));
	}

}
