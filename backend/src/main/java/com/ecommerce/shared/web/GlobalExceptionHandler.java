package com.ecommerce.shared.web;

import java.net.URI;
import java.util.Comparator;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import tools.jackson.databind.exc.UnrecognizedPropertyException;

import com.ecommerce.shared.domain.BusinessRuleException;
import com.ecommerce.shared.domain.ConflictException;
import com.ecommerce.shared.domain.InvalidCredentialsException;
import com.ecommerce.shared.domain.ResourceNotFoundException;

/**
 * Turns every exception into an RFC 9457 {@link ProblemDetail}.
 *
 * <p>Rules: the body never contains stack traces, SQL, class names or parser
 * internals; every body has {@code instance} and a {@code traceId} that matches the
 * {@code X-Request-Id} header and the log line; validation errors list each invalid
 * field without echoing the rejected value. Unexpected exceptions become a generic
 * 500 and are logged once with the full stack trace.
 *
 * <p>Security exceptions raised in the filter chain (401, 403) are routed here by the
 * entry point and access-denied handler in {@code SecurityConfig}, so they share this format.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	static final String TRACE_ID = "traceId";

	static final String ERRORS = "errors";

	// ---- Validation (400) -------------------------------------------------------

	@Override
	protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return handleExceptionInternal(ex, validationProblem(fieldErrors(ex.getBindingResult())), headers, status,
				request);
	}

	@Override
	protected @Nullable ResponseEntity<Object> handleHandlerMethodValidationException(
			HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		List<InvalidField> errors = ex.getParameterValidationResults()
			.stream()
			.flatMap(result -> result.getResolvableErrors()
				.stream()
				.map(error -> new InvalidField(fieldName(result.getMethodParameter().getParameterName(), error),
						error.getDefaultMessage())))
			.sorted(Comparator.comparing(InvalidField::field))
			.toList();
		return handleExceptionInternal(ex, validationProblem(errors), headers, HttpStatus.BAD_REQUEST, request);
	}

	@ExceptionHandler(ConstraintViolationException.class)
	ResponseEntity<ProblemDetail> handleConstraintViolation(ConstraintViolationException ex,
			HttpServletRequest request) {
		List<InvalidField> errors = ex.getConstraintViolations()
			.stream()
			.map(violation -> new InvalidField(leafName(violation), violation.getMessage()))
			.sorted(Comparator.comparing(InvalidField::field))
			.toList();
		return respond(validationProblem(errors), request);
	}

	@Override
	protected @Nullable ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
				"The request body is missing, malformed or contains fields that are not accepted.");
		problem.setTitle("Unreadable request body");
		if (ex.getMostSpecificCause() instanceof UnrecognizedPropertyException unknown) {
			problem.setProperty(ERRORS, List.of(new InvalidField(unknown.getPropertyName(), "Unknown field.")));
		}
		return handleExceptionInternal(ex, problem, headers, status, request);
	}

	@Override
	protected @Nullable ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		String name = ex.getPropertyName() != null ? ex.getPropertyName() : "parameter";
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
				"The request has invalid parameters.");
		problem.setTitle("Invalid request");
		problem.setProperty(ERRORS, List.of(new InvalidField(name, "Invalid value.")));
		return handleExceptionInternal(ex, problem, headers, status, request);
	}

	// ---- Not found (404) ----------------------------------------------------------

	@Override
	protected @Nullable ResponseEntity<Object> handleNoResourceFoundException(NoResourceFoundException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND,
				"The requested resource was not found.");
		return handleExceptionInternal(ex, problem, headers, status, request);
	}

	@ExceptionHandler(ResourceNotFoundException.class)
	ResponseEntity<ProblemDetail> handleNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
		return respond(ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage()), request);
	}

	// ---- Conflicts (409) and business rules (422) ---------------------------------

	@ExceptionHandler(ConflictException.class)
	ResponseEntity<ProblemDetail> handleConflict(ConflictException ex, HttpServletRequest request) {
		return respond(ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage()), request);
	}

	@ExceptionHandler(DataIntegrityViolationException.class)
	ResponseEntity<ProblemDetail> handleDataIntegrity(DataIntegrityViolationException ex,
			HttpServletRequest request) {
		// The cause names tables and constraints: log it, never return it.
		log.warn("Data integrity violation: {}", ex.getMostSpecificCause().getMessage());
		return respond(ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
				"The request conflicts with the current state of the data."), request);
	}

	@ExceptionHandler(OptimisticLockingFailureException.class)
	ResponseEntity<ProblemDetail> handleOptimisticLock(OptimisticLockingFailureException ex,
			HttpServletRequest request) {
		return respond(ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
				"The resource was changed by another request. Reload it and try again."), request);
	}

	@ExceptionHandler(BusinessRuleException.class)
	ResponseEntity<ProblemDetail> handleBusinessRule(BusinessRuleException ex, HttpServletRequest request) {
		return respond(ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage()),
				request);
	}

	// ---- Contention (503) ---------------------------------------------------------

	@ExceptionHandler({ PessimisticLockingFailureException.class, QueryTimeoutException.class })
	ResponseEntity<ProblemDetail> handleContention(DataAccessException ex, HttpServletRequest request) {
		// A row lock or a statement waited longer than the configured timeout: the
		// transaction rolled back, so the client can safely retry.
		log.warn("Database contention on {} {}: {}", request.getMethod(), request.getRequestURI(),
				ex.getClass().getSimpleName());
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
				"The service is busy. Nothing was changed; try again in a moment.");
		enrich(problem, request);
		return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
			.header(HttpHeaders.RETRY_AFTER, "1")
			.body(problem);
	}

	// ---- Security (401, 403) ------------------------------------------------------

	@ExceptionHandler(AuthenticationException.class)
	ResponseEntity<ProblemDetail> handleAuthentication(AuthenticationException ex, HttpServletRequest request) {
		// The exception type says why (missing, expired or invalid token); the token itself is never logged.
		log.info("Security event: authentication failed on {} {} ({})", request.getMethod(),
				request.getRequestURI(), ex.getClass().getSimpleName());
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED,
				"Authentication is required to access this resource.");
		enrich(problem, request);
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
			.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
			.body(problem);
	}

	@ExceptionHandler(InvalidCredentialsException.class)
	ResponseEntity<ProblemDetail> handleInvalidCredentials(InvalidCredentialsException ex,
			HttpServletRequest request) {
		return respond(ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage()), request);
	}

	@ExceptionHandler(AccessDeniedException.class)
	ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
		log.warn("Security event: access denied on {} {} for user {}", request.getMethod(), request.getRequestURI(),
				request.getUserPrincipal() != null ? request.getUserPrincipal().getName() : "anonymous");
		return respond(ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN,
				"You do not have permission to perform this action."), request);
	}

	// ---- Rate limit (429) -----------------------------------------------------------

	@ExceptionHandler(RateLimitExceededException.class)
	ResponseEntity<ProblemDetail> handleRateLimit(RateLimitExceededException ex, HttpServletRequest request) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS,
				"Too many requests. Try again later.");
		enrich(problem, request);
		return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
			.header(HttpHeaders.RETRY_AFTER, Long.toString(ex.getRetryAfterSeconds()))
			.body(problem);
	}

	// ---- Anything else (500) ------------------------------------------------------

	@ExceptionHandler(Exception.class)
	ResponseEntity<ProblemDetail> handleUnexpected(Exception ex, HttpServletRequest request) {
		log.error("Unhandled exception on {} {}", request.getMethod(), request.getRequestURI(), ex);
		return respond(ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
				"An unexpected error occurred. Quote the traceId if you contact support."), request);
	}

	// ---- Common -------------------------------------------------------------------

	@Override
	protected @Nullable ResponseEntity<Object> handleExceptionInternal(Exception ex, @Nullable Object body,
			HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
		// The base class builds the body for framework exceptions when none is given,
		// so enrich the final body rather than the argument.
		ResponseEntity<Object> response = super.handleExceptionInternal(ex, body, headers, statusCode, request);
		if (response != null && response.getBody() instanceof ProblemDetail problem
				&& request instanceof ServletWebRequest servletRequest) {
			enrich(problem, servletRequest.getRequest());
		}
		return response;
	}

	private static ResponseEntity<ProblemDetail> respond(ProblemDetail problem, HttpServletRequest request) {
		enrich(problem, request);
		return ResponseEntity.status(problem.getStatus()).body(problem);
	}

	private static void enrich(ProblemDetail problem, HttpServletRequest request) {
		problem.setInstance(URI.create(request.getRequestURI()));
		String traceId = MDC.get(RequestIdFilter.MDC_KEY);
		if (traceId != null) {
			problem.setProperty(TRACE_ID, traceId);
		}
	}

	private static ProblemDetail validationProblem(List<InvalidField> errors) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
				"The request has invalid fields.");
		problem.setTitle("Invalid request");
		problem.setProperty(ERRORS, errors);
		return problem;
	}

	private static List<InvalidField> fieldErrors(BindingResult result) {
		return result.getAllErrors()
			.stream()
			.map(error -> error instanceof FieldError fieldError
					? new InvalidField(fieldError.getField(),
							// A conversion failure's default message names Java types: never return it.
							fieldError.isBindingFailure() ? "Invalid value." : fieldError.getDefaultMessage())
					: new InvalidField(error.getObjectName(), error.getDefaultMessage()))
			.sorted(Comparator.comparing(InvalidField::field))
			.toList();
	}

	private static String fieldName(@Nullable String parameterName, MessageSourceResolvable error) {
		if (error instanceof FieldError fieldError) {
			return fieldError.getField();
		}
		return parameterName != null ? parameterName : "parameter";
	}

	private static String leafName(ConstraintViolation<?> violation) {
		String name = "parameter";
		for (Path.Node node : violation.getPropertyPath()) {
			if (node.getName() != null) {
				name = node.getName();
			}
		}
		return name;
	}

}
