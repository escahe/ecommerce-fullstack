package com.ecommerce.catalog.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;

import java.math.BigDecimal;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;

import com.ecommerce.catalog.application.port.out.ProductRepository;
import com.ecommerce.catalog.domain.Category;
import com.ecommerce.catalog.domain.InsufficientStockException;
import com.ecommerce.catalog.domain.Product;
import com.ecommerce.shared.domain.BusinessRuleException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class StockReservationServiceTest {

	@Mock
	private ProductRepository products;

	private StockReservationService service;

	private Product keyboard;

	private Product mouse;

	@BeforeEach
	void setUp() {
		service = new StockReservationService(products);
		Category electronics = new Category("Electronics");
		keyboard = product(3L, "Keyboard", electronics);
		mouse = product(8L, "Mouse", electronics);
	}

	@Test
	void decrementsEveryProductInAscendingIdOrderAndReturnsThem() {
		given(products.findAllById(List.of(3L, 8L))).willReturn(List.of(mouse, keyboard));
		given(products.decrementStock(anyLong(), anyInt())).willReturn(true);

		List<Product> reserved = service.reserve(quantities(8L, 1, 3L, 2));

		assertThat(reserved).containsExactly(keyboard, mouse);
		InOrder order = inOrder(products);
		order.verify(products).decrementStock(3L, 2);
		order.verify(products).decrementStock(8L, 1);
	}

	@Test
	void anUnknownProductIsABusinessRuleAndNothingIsReserved() {
		given(products.findAllById(List.of(3L, 99L))).willReturn(List.of(keyboard));

		assertThatThrownBy(() -> service.reserve(quantities(3L, 1, 99L, 1))).isInstanceOf(BusinessRuleException.class)
			.hasMessage("Product 99 does not exist.");
		then(products).should(never()).decrementStock(anyLong(), anyInt());
	}

	@Test
	void anInactiveProductIsABusinessRuleAndNothingIsReserved() {
		mouse.deactivate();
		given(products.findAllById(List.of(3L, 8L))).willReturn(List.of(keyboard, mouse));

		assertThatThrownBy(() -> service.reserve(quantities(3L, 1, 8L, 1))).isInstanceOf(BusinessRuleException.class)
			.hasMessage("Product 8 is no longer available.");
		then(products).should(never()).decrementStock(anyLong(), anyInt());
	}

	@Test
	void notEnoughUnitsIsAConflictNamingTheProduct() {
		given(products.findAllById(List.of(3L, 8L))).willReturn(List.of(keyboard, mouse));
		given(products.decrementStock(3L, 1)).willReturn(true);
		given(products.decrementStock(8L, 5)).willReturn(false);

		assertThatThrownBy(() -> service.reserve(quantities(3L, 1, 8L, 5)))
			.isInstanceOfSatisfying(InsufficientStockException.class,
					ex -> assertThat(ex.getProductId()).isEqualTo(8L))
			.hasMessage("Not enough stock for product 8.");
	}

	private static SortedMap<Long, Integer> quantities(Long id1, int q1, Long id2, int q2) {
		SortedMap<Long, Integer> quantities = new TreeMap<>();
		quantities.put(id1, q1);
		quantities.put(id2, q2);
		return quantities;
	}

	private static Product product(Long id, String name, Category category) {
		Product product = new Product(name, null, BigDecimal.TEN, 5, null, category);
		ReflectionTestUtils.setField(product, "id", id);
		return product;
	}

}
