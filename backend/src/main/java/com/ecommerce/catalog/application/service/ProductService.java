package com.ecommerce.catalog.application.service;

import com.ecommerce.catalog.application.port.in.GetProductQuery;
import com.ecommerce.catalog.application.port.in.ManageProductsUseCase;
import com.ecommerce.catalog.application.port.in.ProductSearchCriteria;
import com.ecommerce.catalog.application.port.in.ProductSort;
import com.ecommerce.catalog.application.port.in.ProductView;
import com.ecommerce.catalog.application.port.in.SearchProductsQuery;
import com.ecommerce.catalog.application.port.out.CategoryRepository;
import com.ecommerce.catalog.application.port.out.ProductRepository;
import com.ecommerce.catalog.domain.Category;
import com.ecommerce.catalog.domain.Product;
import com.ecommerce.catalog.domain.ProductModifiedException;
import com.ecommerce.shared.application.PageQuery;
import com.ecommerce.shared.application.PageResult;
import com.ecommerce.shared.domain.BusinessRuleException;
import com.ecommerce.shared.domain.ResourceNotFoundException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class ProductService implements SearchProductsQuery, GetProductQuery, ManageProductsUseCase {

	private static final Logger log = LoggerFactory.getLogger(ProductService.class);

	private final ProductRepository products;

	private final CategoryRepository categories;

	ProductService(ProductRepository products, CategoryRepository categories) {
		this.products = products;
		this.categories = categories;
	}

	@Override
	@Transactional(readOnly = true)
	public PageResult<ProductView> search(ProductSearchCriteria criteria, PageQuery page, ProductSort sort) {
		return products.search(criteria, page, sort).map(ProductView::from);
	}

	@Override
	@Transactional(readOnly = true)
	public ProductView getProduct(Long id) {
		return ProductView.from(products.findByIdWithCategory(id).orElseThrow(() -> notFound(id)));
	}

	@Override
	@Transactional
	public ProductView create(ProductDetails details) {
		Product product = products.save(new Product(details.name(), details.description(), details.price(),
				details.stock(), details.imageUrl(), category(details.categoryId())));
		log.info("Product {} created", product.getId());
		return ProductView.from(product);
	}

	@Override
	@Transactional
	public ProductView update(Long id, long expectedVersion, ProductDetails details) {
		Product product = products.findById(id).orElseThrow(() -> notFound(id));
		// Checked here for an edit based on an old read; @Version still guards the
		// short window between this read and the flush.
		if (product.getVersion() != expectedVersion) {
			throw new ProductModifiedException();
		}
		product.update(details.name(), details.description(), details.price(), details.stock(), details.imageUrl(),
				category(details.categoryId()));
		// Flush now: a concurrent change fails here (409), and the response carries the new version.
		Product saved = products.saveAndFlush(product);
		log.info("Product {} updated", id);
		return ProductView.from(saved);
	}

	@Override
	@Transactional
	public void deactivate(Long id) {
		Product product = products.findById(id).orElseThrow(() -> notFound(id));
		if (product.isActive()) {
			product.deactivate();
			log.info("Product {} deactivated", id);
		}
	}

	private Category category(Long categoryId) {
		return categories.findById(categoryId)
			.orElseThrow(() -> new BusinessRuleException("Category %d does not exist.".formatted(categoryId)));
	}

	private static ResourceNotFoundException notFound(Long id) {
		return new ResourceNotFoundException("Product", id);
	}

}
