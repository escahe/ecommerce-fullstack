package com.ecommerce.orders.domain;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.ecommerce.catalog.domain.Product;
import com.ecommerce.identity.domain.Customer;
import com.ecommerce.shared.domain.BaseEntity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/**
 * A customer's order. The total is always computed here from the lines, never
 * taken from the client.
 *
 * <p>The optional idempotency key and the hash of the request that created the
 * order are stored together: a retry with the same key and the same body returns
 * this order, and a retry with a different body is rejected.
 */
@Entity
@Table(name = "orders")
public class Order extends BaseEntity {

	/** The id used in the API. Random, so it reveals neither sales volume nor other orders. */
	@Column(name = "public_id", nullable = false, updatable = false)
	private UUID publicId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "customer_id", nullable = false)
	private Customer customer;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private OrderStatus status;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal total = BigDecimal.ZERO.setScale(2);

	@Column(name = "idempotency_key", length = 64)
	private String idempotencyKey;

	@Column(name = "request_hash", length = 128)
	private String requestHash;

	@OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("id")
	private List<OrderItem> items = new ArrayList<>();

	protected Order() {
		// for JPA
	}

	private Order(Customer customer, String idempotencyKey, String requestHash) {
		if ((idempotencyKey == null) != (requestHash == null)) {
			throw new IllegalArgumentException("idempotencyKey and requestHash go together");
		}
		this.publicId = UUID.randomUUID();
		this.customer = Objects.requireNonNull(customer, "customer");
		this.idempotencyKey = idempotencyKey;
		this.requestHash = requestHash;
		this.status = OrderStatus.PLACED;
	}

	/** A new order without an idempotency key. */
	public static Order place(Customer customer) {
		return new Order(customer, null, null);
	}

	/** A new order identified by the client's idempotency key and the hash of its request body. */
	public static Order place(Customer customer, String idempotencyKey, String requestHash) {
		return new Order(customer, Objects.requireNonNull(idempotencyKey, "idempotencyKey"),
				Objects.requireNonNull(requestHash, "requestHash"));
	}

	/**
	 * Adds a line with the product's current name and price. Adding the same product
	 * again increases the quantity of its line, so an order has one line per product.
	 */
	public void addItem(Product product, int quantity) {
		Objects.requireNonNull(product, "product");
		items.stream()
			.filter(item -> item.getProduct().equals(product))
			.findFirst()
			.ifPresentOrElse(item -> item.increaseQuantity(quantity),
					() -> items.add(new OrderItem(this, product, quantity)));
		recalculateTotal();
	}

	public boolean matchesRequest(String otherRequestHash) {
		return requestHash != null && requestHash.equals(otherRequestHash);
	}

	public UUID getPublicId() {
		return publicId;
	}

	public Customer getCustomer() {
		return customer;
	}

	public OrderStatus getStatus() {
		return status;
	}

	public BigDecimal getTotal() {
		return total;
	}

	public String getIdempotencyKey() {
		return idempotencyKey;
	}

	public String getRequestHash() {
		return requestHash;
	}

	public List<OrderItem> getItems() {
		return Collections.unmodifiableList(items);
	}

	private void recalculateTotal() {
		total = items.stream().map(OrderItem::getSubtotal).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2);
	}

}
