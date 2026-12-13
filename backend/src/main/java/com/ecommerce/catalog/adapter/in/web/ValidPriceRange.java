package com.ecommerce.catalog.adapter.in.web;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

/**
 * Cross-field rule of the catalog search: {@code minPrice <= maxPrice} when both are
 * given. The error is reported on {@code minPrice}, so the frontend can show it next
 * to that field.
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ValidPriceRange.Validator.class)
@interface ValidPriceRange {

	String message() default "must not be greater than maxPrice";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

	class Validator implements ConstraintValidator<ValidPriceRange, ProductSearchRequest> {

		@Override
		public boolean isValid(ProductSearchRequest request, ConstraintValidatorContext context) {
			if (request == null || request.minPrice() == null || request.maxPrice() == null
					|| request.minPrice().compareTo(request.maxPrice()) <= 0) {
				return true;
			}
			context.disableDefaultConstraintViolation();
			context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
				.addPropertyNode("minPrice")
				.addConstraintViolation();
			return false;
		}

	}

}
