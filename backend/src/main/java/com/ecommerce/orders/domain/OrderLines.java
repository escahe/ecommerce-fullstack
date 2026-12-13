package com.ecommerce.orders.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;

import com.ecommerce.shared.domain.BusinessRuleException;

/**
 * The products and quantities a customer asks for, merged to one line per product
 * and sorted by product id. Stock is reserved in that order, so two orders never
 * lock the same product rows in opposite orders (no deadlocks).
 */
public final class OrderLines {

	public static final int MAX_LINES = 50;

	public static final int MAX_QUANTITY = 100;

	private final SortedMap<Long, Integer> quantities;

	private OrderLines(SortedMap<Long, Integer> quantities) {
		this.quantities = Collections.unmodifiableSortedMap(quantities);
	}

	/**
	 * Merges the requested lines.
	 *
	 * @throws BusinessRuleException if there are no lines, more than {@value #MAX_LINES}
	 *         products, or more than {@value #MAX_QUANTITY} units of one product
	 */
	public static OrderLines of(List<Line> lines) {
		if (lines == null || lines.isEmpty()) {
			throw new BusinessRuleException("An order needs at least one product.");
		}
		SortedMap<Long, Integer> merged = new TreeMap<>();
		for (Line line : lines) {
			merged.merge(line.productId(), line.quantity(), Math::addExact);
		}
		if (merged.size() > MAX_LINES) {
			throw new BusinessRuleException("An order can contain at most %d products.".formatted(MAX_LINES));
		}
		merged.forEach((productId, quantity) -> {
			if (quantity > MAX_QUANTITY) {
				throw new BusinessRuleException(
						"At most %d units of product %d can be ordered at once.".formatted(MAX_QUANTITY, productId));
			}
		});
		return new OrderLines(merged);
	}

	/** Product id to quantity, in ascending product id order. */
	public SortedMap<Long, Integer> quantities() {
		return quantities;
	}

	/**
	 * SHA-512 (hex) of the merged lines. Two requests that ask for the same products
	 * and quantities have the same hash, whatever the order or splitting of their lines.
	 */
	public String hash() {
		String canonical = quantities.entrySet()
			.stream()
			.map(entry -> entry.getKey() + "x" + entry.getValue())
			.collect(Collectors.joining(","));
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-512");
			return HexFormat.of().formatHex(digest.digest(canonical.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("SHA-512 is required by every Java platform", ex);
		}
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof OrderLines lines && quantities.equals(lines.quantities);
	}

	@Override
	public int hashCode() {
		return quantities.hashCode();
	}

	@Override
	public String toString() {
		return "OrderLines" + quantities;
	}

	/** One requested line. */
	public record Line(Long productId, int quantity) {

		public Line {
			if (productId == null || productId <= 0) {
				throw new IllegalArgumentException("productId must be positive");
			}
			if (quantity <= 0) {
				throw new IllegalArgumentException("quantity must be positive");
			}
		}

	}

}
