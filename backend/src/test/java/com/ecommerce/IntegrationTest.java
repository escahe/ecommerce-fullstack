package com.ecommerce;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;

/**
 * Full application context against a PostgreSQL container, with MockMvc going
 * through the real filter chain (request ID, security, exception handling).
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@SpringBootTest(properties = { TestJwt.SECRET_PROPERTY, "app.security.cors.allowed-origins=" + IntegrationTest.ALLOWED_ORIGIN })
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public @interface IntegrationTest {

	/** The one origin allowed by CORS in integration tests. */
	String ALLOWED_ORIGIN = "https://shop.example.com";

}
