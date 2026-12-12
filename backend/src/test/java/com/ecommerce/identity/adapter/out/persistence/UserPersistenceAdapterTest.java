package com.ecommerce.identity.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import com.ecommerce.PersistenceTest;
import com.ecommerce.identity.application.port.out.UserRepository;
import com.ecommerce.identity.domain.Admin;
import com.ecommerce.identity.domain.Customer;
import com.ecommerce.identity.domain.User;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@PersistenceTest
@Import(UserPersistenceAdapter.class)
class UserPersistenceAdapterTest {

	@Autowired
	private UserRepository users;

	@Autowired
	private TestEntityManager entityManager;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void storesBothSubtypesInOneTableWithTheRoleAsDiscriminator() {
		Customer customer = users.save(new Customer("customer@example.com", "hash", "A Customer"));
		Admin admin = users.save(new Admin("admin@example.com", "hash", "An Admin"));
		entityManager.flush();

		assertThat(jdbc.queryForObject("select role from users where id = ?", String.class, customer.getId()))
			.isEqualTo("CUSTOMER");
		assertThat(jdbc.queryForObject("select role from users where id = ?", String.class, admin.getId()))
			.isEqualTo("ADMIN");
		assertThat(customer.getCreatedAt()).isNotNull().isEqualTo(customer.getUpdatedAt());
	}

	@Test
	void polymorphicLookupReturnsTheRightSubtype() {
		Customer saved = users.save(new Customer("jane@example.com", "hash", "Jane"));
		saved.updateContactDetails("1 Main St", "+1 555 0100");
		users.save(new Admin("root@example.com", "hash", "Root"));
		entityManager.flush();
		entityManager.clear();

		User customer = users.findByEmail("jane@example.com").orElseThrow();
		User admin = users.findByPublicId(users.findByEmail("root@example.com").orElseThrow().getPublicId())
			.orElseThrow();

		assertThat(customer).isInstanceOf(Customer.class);
		assertThat(((Customer) customer).getShippingAddress()).isEqualTo("1 Main St");
		assertThat(admin).isInstanceOf(Admin.class);
	}

	@Test
	void everyUserGetsARandomPublicIdApartFromTheInternalKey() {
		Customer first = users.save(new Customer("first@example.com", "hash", "First"));
		Customer second = users.save(new Customer("second@example.com", "hash", "Second"));
		entityManager.flush();

		assertThat(first.getPublicId()).isNotNull().isNotEqualTo(second.getPublicId());
		assertThat(jdbc.queryForObject("select public_id from users where id = ?", UUID.class, first.getId()))
			.isEqualTo(first.getPublicId());
		assertThat(users.findByPublicId(UUID.randomUUID())).isEmpty();
	}

	@Test
	void rowsInsertedWithPlainSqlAlsoGetAPublicId() {
		jdbc.update(insertUser("CUSTOMER", "sql@example.com", null));

		assertThat(jdbc.queryForObject("select public_id from users where email = ?", UUID.class,
				"sql@example.com"))
			.isNotNull();
	}

	@Test
	void emailLookupIsCaseInsensitive() {
		users.save(new Customer("jane@example.com", "hash", "Jane"));
		entityManager.flush();

		assertThat(users.findByEmail("  JANE@Example.com ")).isPresent();
		assertThat(users.existsByEmail("Jane@EXAMPLE.com")).isTrue();
		assertThat(users.existsByEmail("john@example.com")).isFalse();
	}

	@Test
	void theDatabaseRejectsADuplicateEmail() {
		users.save(new Customer("jane@example.com", "hash", "Jane"));
		entityManager.flush();

		// The entity normalizes the email, so the unique constraint sees the same value.
		assertThatThrownBy(() -> users.save(new Admin("JANE@example.com", "hash", "Jane again")))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("uk_users_email");
	}

	@Test
	void theDatabaseRejectsAnUpperCaseEmailWrittenOutsideTheApplication() {
		assertThatThrownBy(() -> jdbc.update(insertUser("CUSTOMER", "Jane@Example.com", null)))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("ck_users_email_lower_case");
	}

	@Test
	void theDatabaseRejectsCustomerFieldsOnAnAdmin() {
		assertThatThrownBy(() -> jdbc.update(insertUser("ADMIN", "admin@example.com", "'1 Main St'")))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("ck_users_admin_has_no_customer_fields");
	}

	@Test
	void theDatabaseRejectsAnUnknownRole() {
		assertThatThrownBy(() -> jdbc.update(insertUser("ROOT", "root@example.com", null)))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("ck_users_role");
	}

	private static String insertUser(String role, String email, String shippingAddressSql) {
		return """
				insert into users (role, email, password_hash, full_name, shipping_address, created_at, updated_at)
				values ('%s', '%s', 'hash', 'Name', %s, now(), now())
				""".formatted(role, email, shippingAddressSql);
	}

}
