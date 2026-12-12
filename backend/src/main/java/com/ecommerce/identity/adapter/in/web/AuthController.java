package com.ecommerce.identity.adapter.in.web;

import java.net.URI;
import java.util.UUID;

import jakarta.validation.Valid;

import com.ecommerce.identity.application.port.in.GetCurrentUserQuery;
import com.ecommerce.identity.application.port.in.LoginUseCase;
import com.ecommerce.identity.application.port.in.LoginUseCase.LoginCommand;
import com.ecommerce.identity.application.port.in.RegisterCustomerUseCase;
import com.ecommerce.identity.application.port.in.RegisterCustomerUseCase.RegisterCustomerCommand;
import com.ecommerce.shared.security.CurrentUserId;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication")
class AuthController {

	private final RegisterCustomerUseCase registerCustomer;

	private final LoginUseCase login;

	private final GetCurrentUserQuery currentUser;

	AuthController(RegisterCustomerUseCase registerCustomer, LoginUseCase login, GetCurrentUserQuery currentUser) {
		this.registerCustomer = registerCustomer;
		this.login = login;
		this.currentUser = currentUser;
	}

	@PostMapping("/register")
	@SecurityRequirements
	@Operation(summary = "Create a customer account and sign in",
			description = "Rate-limited per IP. 409 if the email is already registered.")
	ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
		var result = registerCustomer
			.register(new RegisterCustomerCommand(request.email(), request.password(), request.fullName()));
		return ResponseEntity.created(URI.create("/api/auth/me")).body(AuthResponse.from(result));
	}

	@PostMapping("/login")
	@SecurityRequirements
	@Operation(summary = "Sign in with email and password",
			description = "Rate-limited per IP. 401 with one generic message for an unknown email or a wrong password.")
	AuthResponse login(@Valid @RequestBody LoginRequest request) {
		return AuthResponse.from(login.login(new LoginCommand(request.email(), request.password())));
	}

	@GetMapping("/me")
	@Operation(summary = "The signed-in user")
	UserResponse me(@CurrentUserId UUID userId) {
		return UserResponse.from(currentUser.currentUser(userId));
	}

}
