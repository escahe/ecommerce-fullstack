package com.ecommerce.catalog.application.port.in;

import com.ecommerce.shared.application.PageQuery;
import com.ecommerce.shared.application.PageResult;

public interface SearchProductsQuery {

	/** One page of active products matching every given filter. */
	PageResult<ProductView> search(ProductSearchCriteria criteria, PageQuery page, ProductSort sort);

}
