package com.ecommerce.identity.adapter.in.web;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.nio.charset.StandardCharsets;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

/**
 * Password policy for new passwords: 8 to 72 characters and at most 72 bytes in
 * UTF-8, because BCrypt ignores everything after the 72nd byte. No composition
 * rules (length matters more, as in NIST SP 800-63B). {@code null} is left to
 * {@code @NotNull}.
 */
@Documented
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT })
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = Password.Validator.class)
@interface Password {

	int MIN_LENGTH = 8;

	int MAX_BYTES = 72;

	String message() default "must be 8 to 72 characters long (at most 72 bytes)";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

	class Validator implements ConstraintValidator<Password, String> {

		@Override
		public boolean isValid(String value, ConstraintValidatorContext context) {
			if (value == null) {
				return true;
			}
			return value.codePointCount(0, value.length()) >= MIN_LENGTH
					&& value.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
		}

	}

}
