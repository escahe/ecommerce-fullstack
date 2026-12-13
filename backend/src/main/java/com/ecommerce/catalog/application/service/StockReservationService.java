package com.ecommerce.catalog.application.service;

import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.ecommerce.catalog.application.port.in.StockReservationPort;
import com.ecommerce.catalog.application.port.out.ProductRepository;
import com.ecommerce.catalog.domain.InsufficientStockException;
import com.ecommerce.catalog.domain.Product;
import com.ecommerce.shared.domain.BusinessRuleException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
class StockReservationService implements StockReservationPort {

	private final ProductRepository products;

	StockReservationService(ProductRepository products) {
		this.products = products;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public List<Product> reserve(SortedMap<Long, Integer> quantities) {
		// One query for every product of the order.
		Map<Long, Product> found = products.findAllById(List.copyOf(quantities.keySet()))
			.stream()
			.collect(Collectors.toMap(Product::getId, Function.identity()));
		for (Long productId : quantities.keySet()) {
			Product product = found.get(productId);
			if (product == null) {
				throw new BusinessRuleException("Product %d does not exist.".formatted(productId));
			}
			if (!product.isActive()) {
				throw new BusinessRuleException("Product %d is no longer available.".formatted(productId));
			}
		}
		// Ascending id order (the map is sorted), so concurrent orders lock rows in the same order.
		quantities.forEach((productId, quantity) -> {
			if (!products.decrementStock(productId, quantity)) {
				throw new InsufficientStockException(productId);
			}
		});
		return quantities.keySet().stream().map(found::get).toList();
	}

}
