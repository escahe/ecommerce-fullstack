package com.ecommerce.orders.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;

import com.ecommerce.catalog.application.port.in.StockReservationPort;
import com.ecommerce.catalog.domain.Category;
import com.ecommerce.catalog.domain.InsufficientStockException;
import com.ecommerce.catalog.domain.Product;
import com.ecommerce.identity.application.port.in.FindCustomerQuery;
import com.ecommerce.identity.domain.Customer;
import com.ecommerce.orders.application.port.in.PlaceOrderUseCase.PlaceOrderCommand;
import com.ecommerce.orders.application.port.in.PlaceOrderUseCase.PlacedOrder;
import com.ecommerce.orders.application.port.out.OrderRepository;
import com.ecommerce.orders.domain.IdempotencyKeyReusedException;
import com.ecommerce.orders.domain.Order;
import com.ecommerce.orders.domain.OrderLines;
import com.ecommerce.orders.domain.OrderLines.Line;
import com.ecommerce.shared.domain.ResourceNotFoundException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

@ExtendWith(MockitoExtension.class)
class PlaceOrderServiceTest {

	private static final UUID CUSTOMER_ID = UUID.randomUUID();

	private static final String KEY = "checkout-1";

	private static final List<Line> LINES = List.of(new Line(3L, 2), new Line(8L, 1));

	private static final String HASH = OrderLines.of(LINES).hash();

	@Mock
	private OrderRepository orders;

	@Mock
	private StockReservationPort stock;

	@Mock
	private FindCustomerQuery customers;

	@Mock
	private PlatformTransactionManager transactionManager;

	private PlaceOrderService service;

	private Customer jane;

	private Product keyboard;

	private Product mouse;

	@BeforeEach
	void setUp() {
		given(transactionManager.getTransaction(any())).willReturn(new SimpleTransactionStatus());
		service = new PlaceOrderService(orders, stock, customers, transactionManager);
		jane = new Customer("jane@example.com", "hash", "Jane");
		Category electronics = new Category("Electronics");
		keyboard = product(3L, "Keyboard", "49.90", electronics);
		mouse = product(8L, "Mouse", "19.99", electronics);
	}

	@Test
	void placesAnOrderWithServerSidePricesAndTotal() {
		givenTheOrderCanBeCreated();

		PlacedOrder placed = service.place(new PlaceOrderCommand(CUSTOMER_ID, LINES, null));

		assertThat(placed.replayed()).isFalse();
		assertThat(placed.order().total()).isEqualByComparingTo("119.79");
		assertThat(placed.order().items()).extracting(item -> item.productName() + " x" + item.quantity())
			.containsExactly("Keyboard x2", "Mouse x1");
		then(orders).should(never()).findByCustomerAndIdempotencyKey(any(), any());
	}

	@Test
	void aNewKeyStoresTheKeyAndTheRequestHash() {
		given(orders.findByCustomerAndIdempotencyKey(CUSTOMER_ID, KEY)).willReturn(Optional.empty());
		givenTheOrderCanBeCreated();

		service.place(new PlaceOrderCommand(CUSTOMER_ID, LINES, KEY));

		then(orders).should()
			.saveAndFlush(org.mockito.ArgumentMatchers.argThat(
					order -> KEY.equals(order.getIdempotencyKey()) && HASH.equals(order.getRequestHash())));
	}

	@Test
	void aRetryWithTheSameKeyAndItemsReturnsTheFirstOrderWithoutTakingStock() {
		Order first = existingOrder(HASH);
		given(orders.findByCustomerAndIdempotencyKey(CUSTOMER_ID, KEY)).willReturn(Optional.of(first));

		// Same items written differently: same request.
		PlacedOrder placed = service.place(
				new PlaceOrderCommand(CUSTOMER_ID, List.of(new Line(8L, 1), new Line(3L, 1), new Line(3L, 1)), KEY));

		assertThat(placed.replayed()).isTrue();
		assertThat(placed.order().id()).isEqualTo(first.getPublicId());
		then(stock).should(never()).reserve(any());
		then(orders).should(never()).saveAndFlush(any());
	}

	@Test
	void theSameKeyWithOtherItemsIsRejected() {
		given(orders.findByCustomerAndIdempotencyKey(CUSTOMER_ID, KEY))
			.willReturn(Optional.of(existingOrder("another-hash")));

		assertThatThrownBy(() -> service.place(new PlaceOrderCommand(CUSTOMER_ID, LINES, KEY)))
			.isInstanceOf(IdempotencyKeyReusedException.class);
		then(stock).should(never()).reserve(any());
	}

	@Test
	void losingTheRaceOnTheUniqueKeyReturnsTheWinnersOrder() {
		Order winner = existingOrder(HASH);
		given(orders.findByCustomerAndIdempotencyKey(CUSTOMER_ID, KEY)).willReturn(Optional.empty(),
				Optional.of(winner));
		given(customers.findCustomer(CUSTOMER_ID)).willReturn(Optional.of(jane));
		given(stock.reserve(any())).willReturn(List.of(keyboard, mouse));
		given(orders.saveAndFlush(any())).willThrow(new DataIntegrityViolationException("duplicate key"));

		PlacedOrder placed = service.place(new PlaceOrderCommand(CUSTOMER_ID, LINES, KEY));

		assertThat(placed.replayed()).isTrue();
		assertThat(placed.order().id()).isEqualTo(winner.getPublicId());
	}

	@Test
	void losingTheRaceForTheLastUnitsToTheSameKeyAlsoReturnsTheWinnersOrder() {
		Order winner = existingOrder(HASH);
		given(orders.findByCustomerAndIdempotencyKey(CUSTOMER_ID, KEY)).willReturn(Optional.empty(),
				Optional.of(winner));
		given(customers.findCustomer(CUSTOMER_ID)).willReturn(Optional.of(jane));
		given(stock.reserve(any())).willThrow(new InsufficientStockException(3L));

		assertThat(service.place(new PlaceOrderCommand(CUSTOMER_ID, LINES, KEY)).replayed()).isTrue();
	}

	@Test
	void aFailureWithAKeyButNoOtherOrderIsReported() {
		given(orders.findByCustomerAndIdempotencyKey(CUSTOMER_ID, KEY)).willReturn(Optional.empty());
		given(customers.findCustomer(CUSTOMER_ID)).willReturn(Optional.of(jane));
		given(stock.reserve(any())).willThrow(new InsufficientStockException(3L));

		assertThatThrownBy(() -> service.place(new PlaceOrderCommand(CUSTOMER_ID, LINES, KEY)))
			.isInstanceOf(InsufficientStockException.class);
	}

	@Test
	void anIntegrityViolationWithoutAKeyIsNotHidden() {
		givenTheOrderCanBeCreated();
		given(orders.saveAndFlush(any())).willThrow(new DataIntegrityViolationException("check constraint"));

		assertThatThrownBy(() -> service.place(new PlaceOrderCommand(CUSTOMER_ID, LINES, null)))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void anUnknownCustomerIsNotFoundAndNoStockIsTaken() {
		given(customers.findCustomer(CUSTOMER_ID)).willReturn(Optional.empty());

		assertThatThrownBy(() -> service.place(new PlaceOrderCommand(CUSTOMER_ID, LINES, null)))
			.isInstanceOf(ResourceNotFoundException.class);
		then(stock).should(never()).reserve(any());
	}

	@Test
	void stockIsReservedForTheMergedQuantitiesInProductIdOrder() {
		givenTheOrderCanBeCreated();

		service.place(new PlaceOrderCommand(CUSTOMER_ID,
				List.of(new Line(8L, 1), new Line(3L, 1), new Line(3L, 1)), null));

		SortedMap<Long, Integer> expected = new TreeMap<>();
		expected.put(3L, 2);
		expected.put(8L, 1);
		then(stock).should().reserve(expected);
	}

	private void givenTheOrderCanBeCreated() {
		given(customers.findCustomer(CUSTOMER_ID)).willReturn(Optional.of(jane));
		given(stock.reserve(any())).willReturn(List.of(keyboard, mouse));
		org.mockito.Mockito.lenient()
			.when(orders.saveAndFlush(any()))
			.thenAnswer(invocation -> invocation.getArgument(0));
	}

	private Order existingOrder(String requestHash) {
		Order order = Order.place(jane, KEY, requestHash);
		order.addItem(keyboard, 2);
		order.addItem(mouse, 1);
		return order;
	}

	private static Product product(Long id, String name, String price, Category category) {
		Product product = new Product(name, null, new BigDecimal(price), 10, null, category);
		ReflectionTestUtils.setField(product, "id", id);
		return product;
	}

}
