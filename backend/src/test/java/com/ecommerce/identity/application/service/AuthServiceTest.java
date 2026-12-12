package com.ecommerce.identity.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Optional;

import com.ecommerce.identity.application.port.in.AuthResult;
import com.ecommerce.identity.application.port.in.LoginUseCase.LoginCommand;
import com.ecommerce.identity.application.port.in.RegisterCustomerUseCase.RegisterCustomerCommand;
import com.ecommerce.identity.application.port.out.PasswordHasher;
import com.ecommerce.identity.application.port.out.TokenIssuer;
import com.ecommerce.identity.application.port.out.TokenIssuer.IssuedToken;
import com.ecommerce.identity.application.port.out.UserRepository;
import com.ecommerce.identity.domain.Admin;
import com.ecommerce.identity.domain.Customer;
import com.ecommerce.identity.domain.EmailAlreadyUsedException;
import com.ecommerce.identity.domain.Role;
import com.ecommerce.shared.domain.InvalidCredentialsException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

	private static final String DUMMY_HASH = "dummy-hash";

	@Mock
	private UserRepository users;

	@Mock
	private PasswordHasher passwordHasher;

	@Mock
	private TokenIssuer tokenIssuer;

	private AuthService service;

	@BeforeEach
	void setUp() {
		when(passwordHasher.hash(anyString())).thenReturn(DUMMY_HASH);
		service = new AuthService(users, passwordHasher, tokenIssuer);
	}

	@Test
	void registersACustomerWithAHashedPasswordAndSignsThemIn() {
		when(users.existsByEmail("jane@example.com")).thenReturn(false);
		when(passwordHasher.hash("Secret123!")).thenReturn("bcrypt-hash");
		when(users.save(any(Customer.class))).thenAnswer(call -> withId(call.getArgument(0), 7L));
		when(tokenIssuer.issue(any())).thenReturn(new IssuedToken("token", Duration.ofMinutes(15)));

		AuthResult result = service.register(new RegisterCustomerCommand("jane@example.com", "Secret123!", "Jane"));

		ArgumentCaptor<Customer> saved = ArgumentCaptor.forClass(Customer.class);
		verify(users).save(saved.capture());
		assertThat(saved.getValue().getPasswordHash()).isEqualTo("bcrypt-hash");
		assertThat(result.accessToken()).isEqualTo("token");
		assertThat(result.expiresInSeconds()).isEqualTo(900);
		assertThat(result.user().publicId()).isEqualTo(saved.getValue().getPublicId()).isNotNull();
		assertThat(result.user().role()).isEqualTo(Role.CUSTOMER);
		assertThat(result.toString()).doesNotContain("=token").contains("accessToken=****");
	}

	@Test
	void rejectsAnEmailThatIsAlreadyRegistered() {
		when(users.existsByEmail("jane@example.com")).thenReturn(true);

		assertThatThrownBy(
				() -> service.register(new RegisterCustomerCommand("jane@example.com", "Secret123!", "Jane")))
			.isInstanceOf(EmailAlreadyUsedException.class);
		verify(users, never()).save(any());
	}

	@Test
	void reportsAConcurrentDuplicateRegistrationAsEmailInUse() {
		when(users.existsByEmail("jane@example.com")).thenReturn(false);
		when(users.save(any(Customer.class))).thenThrow(new DataIntegrityViolationException("uk_users_email"));

		assertThatThrownBy(
				() -> service.register(new RegisterCustomerCommand("jane@example.com", "Secret123!", "Jane")))
			.isInstanceOf(EmailAlreadyUsedException.class);
	}

	@Test
	void logsInWithTheRightPassword() {
		Admin admin = withId(new Admin("root@example.com", "stored-hash", "Root"), 1L);
		when(users.findByEmail("root@example.com")).thenReturn(Optional.of(admin));
		when(passwordHasher.matches("Secret123!", "stored-hash")).thenReturn(true);
		when(tokenIssuer.issue(admin)).thenReturn(new IssuedToken("token", Duration.ofMinutes(15)));

		AuthResult result = service.login(new LoginCommand("root@example.com", "Secret123!"));

		assertThat(result.user().role()).isEqualTo(Role.ADMIN);
		assertThat(result.accessToken()).isEqualTo("token");
	}

	@Test
	void rejectsAWrongPassword() {
		Customer customer = withId(new Customer("jane@example.com", "stored-hash", "Jane"), 7L);
		when(users.findByEmail("jane@example.com")).thenReturn(Optional.of(customer));
		when(passwordHasher.matches("wrong", "stored-hash")).thenReturn(false);

		assertThatThrownBy(() -> service.login(new LoginCommand("jane@example.com", "wrong")))
			.isInstanceOf(InvalidCredentialsException.class)
			.hasMessage("Invalid email or password.");
		verify(tokenIssuer, never()).issue(any());
	}

	@Test
	void anUnknownEmailFailsTheSameWayAfterCheckingADummyHash() {
		when(users.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.login(new LoginCommand("nobody@example.com", "Secret123!")))
			.isInstanceOf(InvalidCredentialsException.class)
			.hasMessage("Invalid email or password.");
		// Same cost as a wrong password, so timing does not reveal whether the account exists.
		verify(passwordHasher).matches(eq("Secret123!"), eq(DUMMY_HASH));
	}

	@Test
	void commandsNeverPrintThePassword() {
		assertThat(new LoginCommand("a@example.com", "Secret123!").toString()).doesNotContain("Secret123!");
		assertThat(new RegisterCustomerCommand("a@example.com", "Secret123!", "A").toString())
			.doesNotContain("Secret123!");
		assertThat(new IssuedToken("eyJ.secret.token", Duration.ofMinutes(1)).toString())
			.doesNotContain("eyJ.secret.token");
	}

	private static <T> T withId(T user, long id) {
		ReflectionTestUtils.setField(user, "id", id);
		return user;
	}

}
