package com.ecommerce.catalog.domain;

import java.util.Objects;

import com.ecommerce.shared.domain.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "categories")
public class Category extends BaseEntity {

	@Column(nullable = false, length = 60)
	private String name;

	protected Category() {
		// for JPA
	}

	public Category(String name) {
		this.name = Objects.requireNonNull(name, "name").strip();
	}

	public String getName() {
		return name;
	}

}
