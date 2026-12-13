package com.ecommerce.identity.application.service;

import java.util.Optional;
import java.util.UUID;

import com.ecommerce.identity.application.port.in.FindCustomerQuery;
import com.ecommerce.identity.application.port.out.UserRepository;
import com.ecommerce.identity.domain.Customer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CustomerLookupService implements FindCustomerQuery {

	private final UserRepository users;

	CustomerLookupService(UserRepository users) {
		this.users = users;
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<Customer> findCustomer(UUID publicId) {
		return users.findByPublicId(publicId).filter(Customer.class::isInstance).map(Customer.class::cast);
	}

}
