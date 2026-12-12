package com.ecommerce.identity.application.service;

import java.util.UUID;

import com.ecommerce.identity.application.port.in.GetCurrentUserQuery;
import com.ecommerce.identity.application.port.in.UserView;
import com.ecommerce.identity.application.port.out.UserRepository;
import com.ecommerce.shared.domain.ResourceNotFoundException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CurrentUserService implements GetCurrentUserQuery {

	private final UserRepository users;

	CurrentUserService(UserRepository users) {
		this.users = users;
	}

	@Override
	@Transactional(readOnly = true)
	public UserView currentUser(UUID publicId) {
		return users.findByPublicId(publicId)
			.map(UserView::from)
			.orElseThrow(() -> new ResourceNotFoundException("User", publicId));
	}

}
