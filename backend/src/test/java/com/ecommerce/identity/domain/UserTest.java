package com.ecommerce.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class UserTest {

	@Test
	void storesTheEmailTrimmedAndLowerCased() {
		Customer customer = new Customer("  Jane.Doe@Example.COM ", "hash", " Jane Doe ");

		assertThat(customer.getEmail()).isEqualTo("jane.doe@example.com");
		assertThat(customer.getFullName()).isEqualTo("Jane Doe");
	}

	@Test
	void eachSubtypeReportsItsRole() {
		assertThat(new Customer("c@example.com", "hash", "C").getRole()).isEqualTo(Role.CUSTOMER);
		assertThat(new Admin("a@example.com", "hash", "A").getRole()).isEqualTo(Role.ADMIN);
	}

	@Test
	void eachUserGetsItsOwnRandomPublicId() {
		assertThat(new Customer("a@example.com", "hash", "A").getPublicId()).isNotNull()
			.isNotEqualTo(new Customer("a@example.com", "hash", "A").getPublicId());
	}

	@Test
	void transientEntitiesAreOnlyEqualToThemselves() {
		Customer first = new Customer("c@example.com", "hash", "C");
		Customer second = new Customer("c@example.com", "hash", "C");

		assertThat(first).isEqualTo(first).isNotEqualTo(second).hasSameHashCodeAs(second);
	}

	@Test
	void customerContactDetailsAndPasswordCanChange() {
		Customer customer = new Customer("c@example.com", "old-hash", "C");

		customer.updateContactDetails("1 Main St", "+1 555 0100");
		customer.changePasswordHash("new-hash");

		assertThat(customer.getShippingAddress()).isEqualTo("1 Main St");
		assertThat(customer.getPhone()).isEqualTo("+1 555 0100");
		assertThat(customer.getPasswordHash()).isEqualTo("new-hash");
	}

}
