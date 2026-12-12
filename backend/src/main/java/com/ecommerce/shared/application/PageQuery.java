package com.ecommerce.shared.application;

/**
 * A page request as the application layer sees it, independent of Spring Data.
 * The size is capped so no caller can ask for an unbounded list.
 *
 * @param page zero-based page number
 * @param size number of elements per page, from 1 to {@link #MAX_SIZE}
 */
public record PageQuery(int page, int size) {

	public static final int MAX_SIZE = 100;

	public PageQuery {
		if (page < 0) {
			throw new IllegalArgumentException("page must not be negative");
		}
		if (size < 1 || size > MAX_SIZE) {
			throw new IllegalArgumentException("size must be between 1 and " + MAX_SIZE);
		}
	}

}
