package com.ecommerce.catalog.domain;

import java.math.BigDecimal;
import java.util.Objects;

import com.ecommerce.shared.domain.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * A product in the catalog.
 *
 * <p>Stock is not changed through this entity when an order is placed: that is a
 * single conditional UPDATE in the repository, so concurrent orders cannot
 * oversell. {@code @Version} protects admin edits from lost updates.
 */
@Entity
@Table(name = "products")
public class Product extends BaseEntity {

	@Column(nullable = false, length = 120)
	private String name;

	@Column(length = 2000)
	private String description;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal price;

	@Column(nullable = false)
	private int stock;

	@Column(name = "image_url", length = 500)
	private String imageUrl;

	@Column(nullable = false)
	private boolean active = true;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "category_id", nullable = false)
	private Category category;

	@Version
	@Column(nullable = false)
	private long version;

	protected Product() {
		// for JPA
	}

	public Product(String name, String description, BigDecimal price, int stock, String imageUrl,
			Category category) {
		apply(name, description, price, stock, imageUrl, category);
	}

	/** Replaces the editable fields (admin edit). */
	public void update(String name, String description, BigDecimal price, int stock, String imageUrl,
			Category category) {
		apply(name, description, price, stock, imageUrl, category);
	}

	private void apply(String name, String description, BigDecimal price, int stock, String imageUrl,
			Category category) {
		this.name = Objects.requireNonNull(name, "name").strip();
		this.description = description;
		this.price = requireNonNegative(Objects.requireNonNull(price, "price"));
		if (stock < 0) {
			throw new IllegalArgumentException("stock must not be negative");
		}
		this.stock = stock;
		this.imageUrl = imageUrl;
		this.category = Objects.requireNonNull(category, "category");
	}

	/** Soft delete: past orders keep pointing to the product, but it can no longer be bought. */
	public void deactivate() {
		this.active = false;
	}

	public void activate() {
		this.active = true;
	}

	public String getName() {
		return name;
	}

	public String getDescription() {
		return description;
	}

	public BigDecimal getPrice() {
		return price;
	}

	public int getStock() {
		return stock;
	}

	public String getImageUrl() {
		return imageUrl;
	}

	public boolean isActive() {
		return active;
	}

	public Category getCategory() {
		return category;
	}

	public long getVersion() {
		return version;
	}

	private static BigDecimal requireNonNegative(BigDecimal price) {
		if (price.signum() < 0) {
			throw new IllegalArgumentException("price must not be negative");
		}
		return price;
	}

}
