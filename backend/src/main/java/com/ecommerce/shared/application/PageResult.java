package com.ecommerce.shared.application;

import java.util.List;
import java.util.function.Function;

/**
 * One page of results, independent of Spring Data.
 *
 * @param content the elements of this page
 * @param page zero-based page number
 * @param size requested page size
 * @param totalElements number of elements across all pages
 */
public record PageResult<T>(List<T> content, int page, int size, long totalElements) {

	public PageResult {
		content = List.copyOf(content);
	}

	public int totalPages() {
		return (int) ((totalElements + size - 1) / size);
	}

	public <R> PageResult<R> map(Function<? super T, ? extends R> mapper) {
		return new PageResult<>(content.stream().<R>map(mapper).toList(), page, size, totalElements);
	}

}
