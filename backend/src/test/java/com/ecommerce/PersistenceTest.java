package com.ecommerce;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

/**
 * JPA slice against a PostgreSQL container, with the real Flyway migrations and
 * {@code ddl-auto=validate}, so every test also checks that the entities match the
 * schema. Hibernate statistics are on so tests can count the SQL statements a
 * query runs (N+1 checks). Each test runs in a transaction that is rolled back.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@DataJpaTest(showSql = false, properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Import(TestcontainersConfiguration.class)
public @interface PersistenceTest {

}
