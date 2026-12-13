package com.ecommerce.shared.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ecommerce.TestJwt;
import com.ecommerce.shared.domain.BusinessRuleException;
import com.ecommerce.shared.domain.ConflictException;
import com.ecommerce.shared.domain.InvalidCredentialsException;
import com.ecommerce.shared.domain.ResourceNotFoundException;
import com.ecommerce.shared.security.SecurityConfig;

/**
 * One test per exception mapping: status, RFC 9457 body shape, and no internal
 * details (exception messages, SQL, class names) leaking into the response.
 */
@WebMvcTest(controllers = GlobalExceptionHandlerTest.ProbeController.class, properties = TestJwt.SECRET_PROPERTY)
@Import({ SecurityConfig.class, GlobalExceptionHandlerTest.ProbeController.class })
@WithMockUser(roles = "CUSTOMER")
class GlobalExceptionHandlerTest {

	private static final String SECRET_DETAIL = "SELECT * FROM users -- internal detail";

	@Autowired
	private MockMvc mockMvc;

	@Test
	void invalidBodyReturnsEveryInvalidField() throws Exception {
		perform(post("/probe/body").contentType(MediaType.APPLICATION_JSON)
			.content("{\"email\":\"not-an-email\",\"name\":\"\",\"price\":-1}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.title").value("Invalid request"))
			.andExpect(jsonPath("$.errors.length()").value(3))
			.andExpect(jsonPath("$.errors[0].field").value("email"))
			.andExpect(jsonPath("$.errors[1].field").value("name"))
			.andExpect(jsonPath("$.errors[2].field").value("price"))
			.andExpect(content().string(not(containsString("not-an-email"))));
	}

	@Test
	void invalidQueryParameterReturnsFieldError() throws Exception {
		perform(get("/probe/page").param("size", "0")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("size"));
	}

	@Test
	void parameterOfWrongTypeReturns400WithoutParserDetails() throws Exception {
		perform(get("/probe/items/abc")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("id"))
			.andExpect(content().string(not(containsString("NumberFormatException"))));
	}

	@Test
	void malformedJsonReturns400WithoutParserDetails() throws Exception {
		perform(post("/probe/body").contentType(MediaType.APPLICATION_JSON).content("{\"email\":"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.title").value("Unreadable request body"))
			.andExpect(content().string(not(containsString("jackson"))));
	}

	@Test
	void unknownJsonFieldIsRejected() throws Exception {
		perform(post("/probe/body").contentType(MediaType.APPLICATION_JSON)
			.content("{\"email\":\"a@b.co\",\"name\":\"Ana\",\"price\":1,\"role\":\"ADMIN\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("role"));
	}

	@Test
	void constraintViolationFromTheServiceLayerReturnsFieldErrors() throws Exception {
		perform(get("/probe/service-validation")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.length()").value(2))
			.andExpect(jsonPath("$.errors[0].field").value("email"))
			.andExpect(jsonPath("$.errors[1].field").value("name"));
	}

	@Test
	void resourceNotFoundReturns404() throws Exception {
		perform(get("/probe/not-found")).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.detail").value("Product 42 was not found."));
	}

	@Test
	void unknownRouteReturns404() throws Exception {
		perform(get("/probe/does-not-exist")).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.detail").value("The requested resource was not found."));
	}

	@Test
	void conflictReturns409() throws Exception {
		perform(get("/probe/conflict")).andExpect(status().isConflict())
			.andExpect(jsonPath("$.detail").value("Email already used."));
	}

	@Test
	void dataIntegrityViolationReturns409WithoutSql() throws Exception {
		perform(get("/probe/integrity")).andExpect(status().isConflict())
			.andExpect(content().string(not(containsString("SELECT"))));
	}

	@Test
	void optimisticLockReturns409() throws Exception {
		perform(get("/probe/optimistic-lock")).andExpect(status().isConflict());
	}

	@ParameterizedTest
	@ValueSource(strings = { "/probe/lock-timeout", "/probe/statement-timeout" })
	void lockAndStatementTimeoutsReturn503WithRetryAfterAndNoSql(String path) throws Exception {
		perform(get(path)).andExpect(status().isServiceUnavailable())
			.andExpect(header().string("Retry-After", "1"))
			.andExpect(jsonPath("$.detail").value("The service is busy. Nothing was changed; try again in a moment."))
			.andExpect(content().string(not(containsString(SECRET_DETAIL))));
	}

	@Test
	void businessRuleReturns422() throws Exception {
		perform(get("/probe/business-rule")).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.detail").value("Product is not active."));
	}

	@Test
	void invalidCredentialsReturn401WithTheGenericMessage() throws Exception {
		perform(get("/probe/invalid-credentials")).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.detail").value("Invalid email or password."));
	}

	@Test
	void rateLimitReturns429WithRetryAfter() throws Exception {
		perform(get("/probe/rate-limited")).andExpect(status().isTooManyRequests())
			.andExpect(header().string("Retry-After", "42"))
			.andExpect(jsonPath("$.detail").value("Too many requests. Try again later."));
	}

	@Test
	void missingRoleReturns403() throws Exception {
		perform(get("/probe/admin-only")).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.status").value(403));
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	void requiredRoleIsAllowed() throws Exception {
		mockMvc.perform(get("/probe/admin-only")).andExpect(status().isOk());
	}

	@Test
	void unsupportedMethodReturns405() throws Exception {
		perform(post("/probe/not-found")).andExpect(status().isMethodNotAllowed());
	}

	@Test
	void unexpectedExceptionReturnsGeneric500() throws Exception {
		perform(get("/probe/boom")).andExpect(status().isInternalServerError())
			.andExpect(jsonPath("$.detail").value("An unexpected error occurred. Quote the traceId if you contact support."))
			.andExpect(content().string(not(containsString(SECRET_DETAIL))))
			.andExpect(content().string(not(containsString("IllegalStateException"))))
			.andExpect(content().string(not(containsString("at com.ecommerce"))));
	}

	/** Checks the parts every error body shares, then hands back the result. */
	private ResultActions perform(RequestBuilder request) throws Exception {
		return mockMvc.perform(request)
			.andExpect(header().string("Content-Type", MediaType.APPLICATION_PROBLEM_JSON_VALUE))
			.andExpect(jsonPath("$.instance").value(containsString("/probe/")))
			.andExpect(jsonPath("$.traceId").isNotEmpty())
			.andExpect(jsonPath("$.trace").doesNotExist())
			.andExpect(jsonPath("$.exception").doesNotExist());
	}

	record ProbeBody(@NotBlank @Email String email, @NotBlank String name, @Positive BigDecimal price) {
	}

	@RestController
	@RequestMapping("/probe")
	static class ProbeController {

		@PostMapping("/body")
		ProbeBody body(@Valid @RequestBody ProbeBody body) {
			return body;
		}

		@GetMapping("/page")
		int page(@RequestParam @Min(1) int size) {
			return size;
		}

		@GetMapping("/items/{id}")
		long item(@PathVariable long id) {
			return id;
		}

		@GetMapping("/not-found")
		void notFound() {
			throw new ResourceNotFoundException("Product", 42);
		}

		@GetMapping("/conflict")
		void conflict() {
			throw new ConflictException("Email already used.");
		}

		@GetMapping("/integrity")
		void integrity() {
			throw new DataIntegrityViolationException(SECRET_DETAIL);
		}

		@GetMapping("/optimistic-lock")
		void optimisticLock() {
			throw new ObjectOptimisticLockingFailureException("Product", 1L);
		}

		@GetMapping("/lock-timeout")
		void lockTimeout() {
			throw new CannotAcquireLockException(SECRET_DETAIL);
		}

		@GetMapping("/statement-timeout")
		void statementTimeout() {
			throw new QueryTimeoutException(SECRET_DETAIL);
		}

		@GetMapping("/business-rule")
		void businessRule() {
			throw new BusinessRuleException("Product is not active.");
		}

		@GetMapping("/invalid-credentials")
		void invalidCredentials() {
			throw new InvalidCredentialsException();
		}

		@GetMapping("/rate-limited")
		void rateLimited() {
			throw new RateLimitExceededException(42);
		}

		@GetMapping("/admin-only")
		@PreAuthorize("hasRole('ADMIN')")
		String adminOnly() {
			return "ok";
		}

		/** Simulates a {@code @Validated} service rejecting its input. */
		@GetMapping("/service-validation")
		void serviceValidation() {
			try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
				throw new ConstraintViolationException(
						factory.getValidator().validate(new ProbeBody("not-an-email", " ", BigDecimal.ONE)));
			}
		}

		@GetMapping("/boom")
		void boom() {
			throw new IllegalStateException(SECRET_DETAIL);
		}

	}

}
