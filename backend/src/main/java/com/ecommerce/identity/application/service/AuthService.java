package com.ecommerce.identity.application.service;

import java.util.Optional;
import java.util.UUID;

import com.ecommerce.identity.application.port.in.AuthResult;
import com.ecommerce.identity.application.port.in.LoginUseCase;
import com.ecommerce.identity.application.port.in.RegisterCustomerUseCase;
import com.ecommerce.identity.application.port.in.UserView;
import com.ecommerce.identity.application.port.out.PasswordHasher;
import com.ecommerce.identity.application.port.out.TokenIssuer;
import com.ecommerce.identity.application.port.out.TokenIssuer.IssuedToken;
import com.ecommerce.identity.application.port.out.UserRepository;
import com.ecommerce.identity.domain.Customer;
import com.ecommerce.identity.domain.EmailAlreadyUsedException;
import com.ecommerce.identity.domain.User;
import com.ecommerce.shared.domain.InvalidCredentialsException;
import com.ecommerce.shared.logging.SensitiveData;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AuthService implements RegisterCustomerUseCase, LoginUseCase {

	private static final Logger log = LoggerFactory.getLogger(AuthService.class);

	private final UserRepository users;

	private final PasswordHasher passwordHasher;

	private final TokenIssuer tokenIssuer;

	/**
	 * Checked when the email is unknown, so a failed login takes as long as a wrong
	 * password and response times do not reveal which emails have accounts.
	 */
	private final String dummyHash;

	AuthService(UserRepository users, PasswordHasher passwordHasher, TokenIssuer tokenIssuer) {
		this.users = users;
		this.passwordHasher = passwordHasher;
		this.tokenIssuer = tokenIssuer;
		this.dummyHash = passwordHasher.hash(UUID.randomUUID().toString());
	}

	@Override
	@Transactional
	public AuthResult register(RegisterCustomerCommand command) {
		if (users.existsByEmail(command.email())) {
			log.info("Security event: registration rejected, email in use ({})",
					SensitiveData.maskEmail(command.email()));
			throw new EmailAlreadyUsedException();
		}
		Customer customer;
		try {
			customer = users.save(
					new Customer(command.email(), passwordHasher.hash(command.password()), command.fullName()));
		}
		catch (DataIntegrityViolationException ex) {
			// Two registrations with the same email at the same time: the unique constraint decides.
			throw new EmailAlreadyUsedException();
		}
		log.info("Security event: customer {} registered", customer.getPublicId());
		return authenticated(customer);
	}

	@Override
	@Transactional(readOnly = true)
	public AuthResult login(LoginCommand command) {
		Optional<User> user = users.findByEmail(command.email());
		String hash = user.map(User::getPasswordHash).orElse(dummyHash);
		boolean passwordMatches = passwordHasher.matches(command.password(), hash);
		if (user.isEmpty() || !passwordMatches) {
			log.warn("Security event: login failed for {}", SensitiveData.maskEmail(command.email()));
			throw new InvalidCredentialsException();
		}
		log.info("Security event: user {} logged in", user.get().getPublicId());
		return authenticated(user.get());
	}

	private AuthResult authenticated(User user) {
		IssuedToken token = tokenIssuer.issue(user);
		return new AuthResult(token.value(), token.lifetime().toSeconds(), UserView.from(user));
	}

}
