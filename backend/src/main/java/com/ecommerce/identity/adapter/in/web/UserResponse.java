package com.ecommerce.identity.adapter.in.web;

import com.ecommerce.identity.application.port.in.UserView;

/** The client needs no user id: requests are tied to the user through the token. */
record UserResponse(String email, String fullName, String role) {

	static UserResponse from(UserView user) {
		return new UserResponse(user.email(), user.fullName(), user.role().name());
	}

}
