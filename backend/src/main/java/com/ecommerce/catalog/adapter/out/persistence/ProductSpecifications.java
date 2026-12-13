package com.ecommerce.catalog.adapter.out.persistence;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import jakarta.persistence.criteria.Predicate;

import com.ecommerce.catalog.application.port.in.ProductSearchCriteria;
import com.ecommerce.catalog.application.port.in.ProductSort;
import com.ecommerce.catalog.domain.Product;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

/**
 * Builds the catalog search with the Criteria API: every value is a bound
 * parameter, never part of the query text, so filters cannot inject SQL.
 */
final class ProductSpecifications {

	static final char LIKE_ESCAPE = '\\';

	private ProductSpecifications() {
	}

	static Specification<Product> matching(ProductSearchCriteria criteria) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.isTrue(root.get("active")));
			if (criteria.name() != null) {
				// lower(name) matches the trigram index ix_products_name_trgm.
				predicates.add(cb.like(cb.lower(root.get("name")), containsPattern(criteria.name()), LIKE_ESCAPE));
			}
			if (criteria.categoryId() != null) {
				predicates.add(cb.equal(root.get("category").get("id"), criteria.categoryId()));
			}
			if (criteria.minPrice() != null) {
				predicates.add(cb.greaterThanOrEqualTo(root.get("price"), criteria.minPrice()));
			}
			if (criteria.maxPrice() != null) {
				predicates.add(cb.lessThanOrEqualTo(root.get("price"), criteria.maxPrice()));
			}
			return cb.and(predicates.toArray(Predicate[]::new));
		};
	}

	/** The id tie-breaker keeps pages stable when several products share the sort value. */
	static Sort sort(ProductSort sort) {
		String property = switch (sort.field()) {
			case NAME -> "name";
			case PRICE -> "price";
			case CREATED_AT -> "createdAt";
		};
		Sort.Direction direction = sort.direction() == ProductSort.Direction.DESC ? Sort.Direction.DESC
				: Sort.Direction.ASC;
		return Sort.by(direction, property).and(Sort.by(direction, "id"));
	}

	/** {@code %} and {@code _} typed by the user are matched literally, not as wildcards. */
	static String containsPattern(String text) {
		String escaped = text.toLowerCase(Locale.ROOT)
			.replace("\\", "\\\\")
			.replace("%", "\\%")
			.replace("_", "\\_");
		return "%" + escaped + "%";
	}

}
