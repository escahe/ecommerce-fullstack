package com.ecommerce.identity.domain;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

import com.ecommerce.shared.domain.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.Table;

/**
 * A person who can sign in. Customers and admins share one table (single-table
 * inheritance): they have almost the same columns, a login looks a user up by
 * email without knowing the subtype, and no join is needed. The {@code role}
 * column is the discriminator and also the user's authority.
 */
@Entity
@Table(name = "users")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "role", discriminatorType = DiscriminatorType.STRING, length = 20)
public abstract class User extends BaseEntity {

	/** The id used outside the server (token subject). Random, so it reveals nothing. */
	@Column(name = "public_id", nullable = false, updatable = false)
	private UUID publicId;

	@Column(nullable = false, length = 254)
	private String email;

	@Column(name = "password_hash", nullable = false)
	private String passwordHash;

	@Column(name = "full_name", nullable = false, length = 100)
	private String fullName;

	protected User() {
		// for JPA
	}

	protected User(String email, String passwordHash, String fullName) {
		this.publicId = UUID.randomUUID();
		this.email = normalizeEmail(email);
		this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
		this.fullName = Objects.requireNonNull(fullName, "fullName").strip();
	}

	/** Emails are compared case-insensitively, so they are stored trimmed and lower-cased. */
	public static String normalizeEmail(String email) {
		return Objects.requireNonNull(email, "email").strip().toLowerCase(Locale.ROOT);
	}

	public abstract Role getRole();

	public UUID getPublicId() {
		return publicId;
	}

	public String getEmail() {
		return email;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public String getFullName() {
		return fullName;
	}

	public void changePasswordHash(String newPasswordHash) {
		this.passwordHash = Objects.requireNonNull(newPasswordHash, "newPasswordHash");
	}

}
