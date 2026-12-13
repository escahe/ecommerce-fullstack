package com.ecommerce;

import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Rows for integration tests, inserted with plain SQL. Integration tests share one
 * database, so every row is unique (random emails and category names) and tests
 * only look at their own rows.
 */
public final class TestData {

	private final JdbcTemplate jdbc;

	public TestData(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** A customer; returns its public id, the token subject. */
	public UUID customer() {
		UUID publicId = UUID.randomUUID();
		jdbc.update("""
				insert into users (public_id, role, email, password_hash, full_name, created_at, updated_at)
				values (?, 'CUSTOMER', ?, 'not-a-real-hash', 'Test Customer', now(), now())""", publicId,
				"customer-" + publicId + "@example.com");
		return publicId;
	}

	public long category() {
		return jdbc.queryForObject(
				"insert into categories (name, created_at, updated_at) values (?, now(), now()) returning id",
				Long.class, "Category " + UUID.randomUUID());
	}

	public long product(long categoryId, String name, String price, int stock) {
		return jdbc.queryForObject("""
				insert into products (name, price, stock, category_id, created_at, updated_at)
				values (?, ?::numeric, ?, ?, now(), now()) returning id""", Long.class, name, price, stock,
				categoryId);
	}

	public int stock(long productId) {
		return jdbc.queryForObject("select stock from products where id = ?", Integer.class, productId);
	}

	public long ordersOf(UUID customerId) {
		return jdbc.queryForObject("""
				select count(*) from orders o join users u on u.id = o.customer_id where u.public_id = ?""",
				Long.class, customerId);
	}

}
