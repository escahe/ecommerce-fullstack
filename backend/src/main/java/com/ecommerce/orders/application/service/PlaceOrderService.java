package com.ecommerce.orders.application.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.ecommerce.catalog.application.port.in.StockReservationPort;
import com.ecommerce.catalog.domain.Product;
import com.ecommerce.identity.application.port.in.FindCustomerQuery;
import com.ecommerce.identity.domain.Customer;
import com.ecommerce.orders.application.port.in.OrderView;
import com.ecommerce.orders.application.port.in.PlaceOrderUseCase;
import com.ecommerce.orders.application.port.out.OrderRepository;
import com.ecommerce.orders.domain.IdempotencyKeyReusedException;
import com.ecommerce.orders.domain.Order;
import com.ecommerce.orders.domain.OrderLines;
import com.ecommerce.shared.domain.ConflictException;
import com.ecommerce.shared.domain.ResourceNotFoundException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Places orders. The work runs in explicit transactions rather than one
 * {@code @Transactional} method because of the idempotency race: when two requests
 * with the same key run at once, the loser's insert hits the unique constraint and
 * its whole transaction (stock included) rolls back; it then reads the winner's
 * order in a new transaction and returns it.
 */
@Service
class PlaceOrderService implements PlaceOrderUseCase {

	private static final Logger log = LoggerFactory.getLogger(PlaceOrderService.class);

	private final OrderRepository orders;

	private final StockReservationPort stock;

	private final FindCustomerQuery customers;

	private final TransactionTemplate writeTransaction;

	private final TransactionTemplate readTransaction;

	PlaceOrderService(OrderRepository orders, StockReservationPort stock, FindCustomerQuery customers,
			PlatformTransactionManager transactionManager) {
		this.orders = orders;
		this.stock = stock;
		this.customers = customers;
		this.writeTransaction = new TransactionTemplate(transactionManager);
		this.readTransaction = new TransactionTemplate(transactionManager);
		this.readTransaction.setReadOnly(true);
	}

	@Override
	public PlacedOrder place(PlaceOrderCommand command) {
		OrderLines lines = OrderLines.of(command.lines());
		String key = command.idempotencyKey();
		if (key == null) {
			return new PlacedOrder(writeTransaction.execute(status -> create(command.customerId(), lines, null, null)),
					false);
		}
		String requestHash = lines.hash();
		Optional<OrderView> existing = readTransaction
			.execute(status -> findExisting(command.customerId(), key, requestHash));
		if (existing.isPresent()) {
			return new PlacedOrder(existing.get(), true);
		}
		try {
			return new PlacedOrder(
					writeTransaction.execute(status -> create(command.customerId(), lines, key, requestHash)), false);
		}
		catch (DataIntegrityViolationException | ConflictException ex) {
			// A concurrent request with the same key may have committed first: our insert
			// then hits the unique constraint, or the winner already took the last units.
			// If no order exists for the key, the failure is real: let it through.
			OrderView winner = readTransaction.execute(status -> findExisting(command.customerId(), key, requestHash))
				.orElseThrow(() -> ex);
			log.info("Order {} replayed for a concurrent request with the same idempotency key", winner.id());
			return new PlacedOrder(winner, true);
		}
	}

	private OrderView create(UUID customerId, OrderLines lines, String key, String requestHash) {
		Customer customer = customers.findCustomer(customerId)
			.orElseThrow(() -> new ResourceNotFoundException("Customer", customerId));
		List<Product> products = stock.reserve(lines.quantities());
		Order order = key == null ? Order.place(customer) : Order.place(customer, key, requestHash);
		for (Product product : products) {
			order.addItem(product, lines.quantities().get(product.getId()));
		}
		Order saved = orders.saveAndFlush(order);
		log.info("Order {} placed with {} lines", saved.getPublicId(), saved.getItems().size());
		return OrderView.from(saved);
	}

	private Optional<OrderView> findExisting(UUID customerId, String key, String requestHash) {
		return orders.findByCustomerAndIdempotencyKey(customerId, key).map(order -> {
			if (!order.matchesRequest(requestHash)) {
				throw new IdempotencyKeyReusedException();
			}
			return OrderView.from(order);
		});
	}

}
