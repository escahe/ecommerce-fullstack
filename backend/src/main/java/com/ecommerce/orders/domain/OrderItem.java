package com.ecommerce.orders.domain;

import java.math.BigDecimal;
import java.util.Objects;

import com.ecommerce.catalog.domain.Product;
import com.ecommerce.shared.domain.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * One line of an order: the join entity of the Order-Product many-to-many. It
 * keeps the quantity and a snapshot of the product's name and price at purchase
 * time, so later catalog changes do not rewrite past orders.
 */
@Entity
@Table(name = "order_items")
public class OrderItem extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "order_id", nullable = false)
	private Order order;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "product_id", nullable = false)
	private Product product;

	@Column(name = "product_name", nullable = false, length = 120)
	private String productName;

	@Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
	private BigDecimal unitPrice;

	@Column(nullable = false)
	private int quantity;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal subtotal;

	protected OrderItem() {
		// for JPA
	}

	OrderItem(Order order, Product product, int quantity) {
		this.order = Objects.requireNonNull(order, "order");
		this.product = Objects.requireNonNull(product, "product");
		this.productName = product.getName();
		this.unitPrice = product.getPrice();
		setQuantity(quantity);
	}

	void increaseQuantity(int extra) {
		setQuantity(Math.addExact(quantity, requirePositive(extra)));
	}

	public Order getOrder() {
		return order;
	}

	public Product getProduct() {
		return product;
	}

	public String getProductName() {
		return productName;
	}

	public BigDecimal getUnitPrice() {
		return unitPrice;
	}

	public int getQuantity() {
		return quantity;
	}

	public BigDecimal getSubtotal() {
		return subtotal;
	}

	private void setQuantity(int newQuantity) {
		this.quantity = requirePositive(newQuantity);
		this.subtotal = unitPrice.multiply(BigDecimal.valueOf(newQuantity)).setScale(2);
	}

	private static int requirePositive(int quantity) {
		if (quantity <= 0) {
			throw new IllegalArgumentException("quantity must be positive");
		}
		return quantity;
	}

}
