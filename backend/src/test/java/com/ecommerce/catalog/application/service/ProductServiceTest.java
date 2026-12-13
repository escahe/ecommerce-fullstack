package com.ecommerce.catalog.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import com.ecommerce.catalog.application.port.in.CategoryView;
import com.ecommerce.catalog.application.port.in.ManageProductsUseCase.ProductDetails;
import com.ecommerce.catalog.application.port.in.ProductSearchCriteria;
import com.ecommerce.catalog.application.port.in.ProductSort;
import com.ecommerce.catalog.application.port.in.ProductView;
import com.ecommerce.catalog.application.port.out.CategoryRepository;
import com.ecommerce.catalog.application.port.out.ProductRepository;
import com.ecommerce.catalog.domain.Category;
import com.ecommerce.catalog.domain.Product;
import com.ecommerce.catalog.domain.ProductModifiedException;
import com.ecommerce.shared.application.PageQuery;
import com.ecommerce.shared.application.PageResult;
import com.ecommerce.shared.domain.BusinessRuleException;
import com.ecommerce.shared.domain.ResourceNotFoundException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

	private static final ProductDetails DETAILS = new ProductDetails("Clean Code", "A book", new BigDecimal("32.99"),
			5, "https://example.com/clean-code.png", 1L);

	@Mock
	private ProductRepository products;

	@Mock
	private CategoryRepository categories;

	private ProductService service;

	private Category books;

	@BeforeEach
	void setUp() {
		service = new ProductService(products, categories);
		books = new Category("Books");
	}

	@Test
	void searchMapsEachProductToAView() {
		Product product = new Product("Clean Code", null, BigDecimal.TEN, 3, null, books);
		PageQuery page = new PageQuery(0, 20);
		given(products.search(ProductSearchCriteria.none(), page, ProductSort.DEFAULT))
			.willReturn(new PageResult<>(List.of(product), 0, 20, 1));

		PageResult<ProductView> result = service.search(ProductSearchCriteria.none(), page, ProductSort.DEFAULT);

		assertThat(result.totalElements()).isEqualTo(1);
		assertThat(result.content()).singleElement().satisfies(view -> {
			assertThat(view.name()).isEqualTo("Clean Code");
			assertThat(view.price()).hasToString("10.00");
			assertThat(view.category()).isEqualTo(new CategoryView(null, "Books"));
			assertThat(view.active()).isTrue();
		});
	}

	@Test
	void getProductFailsWithNotFoundForAnUnknownId() {
		given(products.findByIdWithCategory(99L)).willReturn(Optional.empty());

		assertThatThrownBy(() -> service.getProduct(99L)).isInstanceOf(ResourceNotFoundException.class)
			.hasMessage("Product 99 was not found.");
	}

	@Test
	void createSavesTheProductInItsCategory() {
		given(categories.findById(1L)).willReturn(Optional.of(books));
		given(products.save(any(Product.class))).willAnswer(invocation -> invocation.getArgument(0));

		ProductView created = service.create(DETAILS);

		assertThat(created).extracting(ProductView::name, ProductView::description, ProductView::stock,
				ProductView::imageUrl)
			.containsExactly("Clean Code", "A book", 5, "https://example.com/clean-code.png");
		assertThat(created.category().name()).isEqualTo("Books");
	}

	@Test
	void createRejectsAnUnknownCategory() {
		given(categories.findById(1L)).willReturn(Optional.empty());

		assertThatThrownBy(() -> service.create(DETAILS)).isInstanceOf(BusinessRuleException.class)
			.hasMessage("Category 1 does not exist.");
		then(products).should(never()).save(any());
	}

	@Test
	void updateReplacesTheFieldsWhenTheVersionMatches() {
		Product product = new Product("Old", null, BigDecimal.ONE, 1, null, new Category("Other"));
		given(products.findById(7L)).willReturn(Optional.of(product));
		given(categories.findById(1L)).willReturn(Optional.of(books));
		given(products.saveAndFlush(product)).willReturn(product);

		ProductView updated = service.update(7L, 0, DETAILS);

		assertThat(updated.name()).isEqualTo("Clean Code");
		assertThat(updated.category().name()).isEqualTo("Books");
		assertThat(product.getStock()).isEqualTo(5);
	}

	@Test
	void updateRejectsAnEditBasedOnAnOldVersion() {
		Product product = new Product("Old", null, BigDecimal.ONE, 1, null, books);
		given(products.findById(7L)).willReturn(Optional.of(product));

		assertThatThrownBy(() -> service.update(7L, 3, DETAILS)).isInstanceOf(ProductModifiedException.class);
		assertThat(product.getName()).isEqualTo("Old");
		then(products).should(never()).saveAndFlush(any());
	}

	@Test
	void updateFailsWithNotFoundForAnUnknownId() {
		given(products.findById(7L)).willReturn(Optional.empty());

		assertThatThrownBy(() -> service.update(7L, 0, DETAILS)).isInstanceOf(ResourceNotFoundException.class);
	}

	@Test
	void deactivateIsASoftDeleteAndCanBeRepeated() {
		Product product = new Product("Book", null, BigDecimal.ONE, 1, null, books);
		given(products.findById(7L)).willReturn(Optional.of(product));

		service.deactivate(7L);
		service.deactivate(7L);

		assertThat(product.isActive()).isFalse();
	}

	@Test
	void deactivateFailsWithNotFoundForAnUnknownId() {
		given(products.findById(7L)).willReturn(Optional.empty());

		assertThatThrownBy(() -> service.deactivate(7L)).isInstanceOf(ResourceNotFoundException.class);
	}

	@Test
	void categoriesAreListedAsViews() {
		given(categories.findAllOrderedByName()).willReturn(List.of(books));

		assertThat(new CategoryService(categories).listCategories()).containsExactly(new CategoryView(null, "Books"));
	}

}
