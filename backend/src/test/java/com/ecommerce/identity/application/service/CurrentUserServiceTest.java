package com.ecommerce.identity.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import com.ecommerce.identity.application.port.in.UserView;
import com.ecommerce.identity.application.port.out.UserRepository;
import com.ecommerce.identity.domain.Customer;
import com.ecommerce.identity.domain.Role;
import com.ecommerce.shared.domain.ResourceNotFoundException;

import org.junit.jupiter.api.Test;

class CurrentUserServiceTest {

	private final UserRepository users = mock(UserRepository.class);

	private final CurrentUserService service = new CurrentUserService(users);

	@Test
	void findsTheUserByPublicId() {
		Customer customer = new Customer("jane@example.com", "hash", "Jane");
		when(users.findByPublicId(customer.getPublicId())).thenReturn(Optional.of(customer));

		assertThat(service.currentUser(customer.getPublicId()))
			.isEqualTo(new UserView(customer.getPublicId(), "jane@example.com", "Jane", Role.CUSTOMER));
	}

	@Test
	void aDeletedUserIsNotFound() {
		UUID unknown = UUID.randomUUID();
		when(users.findByPublicId(unknown)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.currentUser(unknown)).isInstanceOf(ResourceNotFoundException.class);
	}

}
