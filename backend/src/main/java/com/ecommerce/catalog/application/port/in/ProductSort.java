package com.ecommerce.catalog.application.port.in;

import java.util.Locale;
import java.util.Objects;

/**
 * Sort order of the catalog search, restricted to an allow-list of fields so a
 * client can never sort by (or probe) an arbitrary column. Ties are always broken
 * by id, which keeps pagination stable.
 */
public record ProductSort(Field field, Direction direction) {

	/** The sortable fields, by their API name. */
	public enum Field {

		NAME("name"), PRICE("price"), CREATED_AT("createdAt");

		private final String apiName;

		Field(String apiName) {
			this.apiName = apiName;
		}

		public String apiName() {
			return apiName;
		}

	}

	public enum Direction {

		ASC, DESC

	}

	/** Accepted by {@link #parse(String)}: {@code name}, {@code price} or {@code createdAt}, optionally {@code ,asc} or {@code ,desc}. */
	public static final String PATTERN = "^(name|price|createdAt)(,(asc|desc))?$";

	public static final ProductSort DEFAULT = new ProductSort(Field.NAME, Direction.ASC);

	public ProductSort {
		Objects.requireNonNull(field, "field");
		Objects.requireNonNull(direction, "direction");
	}

	/**
	 * Parses {@code field[,direction]}; {@code null} or blank gives {@link #DEFAULT}.
	 *
	 * @throws IllegalArgumentException if the value does not match {@link #PATTERN}
	 */
	public static ProductSort parse(String value) {
		if (value == null || value.isBlank()) {
			return DEFAULT;
		}
		if (!value.matches(PATTERN)) {
			throw new IllegalArgumentException("unsupported sort: " + value);
		}
		String[] parts = value.split(",");
		Field field = switch (parts[0]) {
			case "name" -> Field.NAME;
			case "price" -> Field.PRICE;
			default -> Field.CREATED_AT;
		};
		Direction direction = parts.length == 2 ? Direction.valueOf(parts[1].toUpperCase(Locale.ROOT))
				: Direction.ASC;
		return new ProductSort(field, direction);
	}

}
