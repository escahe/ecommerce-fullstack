package com.ecommerce.identity.adapter.in.web;

import java.util.Locale;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Self-registration always creates a customer: the request has no role or id, and
 * unknown fields (such as {@code "role": "ADMIN"}) are rejected.
 */
record RegisterRequest(@NotBlank @Email @Size(max = 254) String email, @NotNull @Password String password,
		@NotBlank @Size(max = 100) String fullName) {

	RegisterRequest {
		email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
		fullName = fullName == null ? null : fullName.strip();
	}

	@Override
	public String toString() {
		return "RegisterRequest[email=%s, password=****, fullName=%s]".formatted(email, fullName);
	}

}
