package com.ecommerce.catalog.domain;

import com.ecommerce.shared.domain.ConflictException;

/** An edit was based on an old version of the product. Maps to 409. */
public class ProductModifiedException extends ConflictException {

	public ProductModifiedException() {
		super("The product was changed by another request. Reload it and try again.");
	}

}
