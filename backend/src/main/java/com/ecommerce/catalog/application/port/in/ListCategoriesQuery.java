package com.ecommerce.catalog.application.port.in;

import java.util.List;

public interface ListCategoriesQuery {

	/**
	 * Every category, ordered by name. Categories are a short reference list that
	 * only changes through migrations, so it is cached and not paginated.
	 */
	List<CategoryView> listCategories();

}
