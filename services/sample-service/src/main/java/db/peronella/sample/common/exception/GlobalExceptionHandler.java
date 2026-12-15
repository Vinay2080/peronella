package db.peronella.sample.common.exception;

import db.peronella.contracts.error.ProblemDetails;
import db.peronella.contracts.tracing.TracingHeaders;
import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Centralized HTTP exception translator producing RFC 7807 {@link ProblemDetail} payloads for
 * {@code sample-service}.
 *
 * <p>Extends {@link ResponseEntityExceptionHandler} so standard Spring MVC client errors (405,
 * 415, missing parameters) are handled here instead of being shadowed by Spring Boot's default
 * {@code ProblemDetailsExceptionHandler} or falling into the {@code 500} catch-all. All endpoints
 * rely on this single advice (enforced by ArchUnit) so responses share {@code timestamp} and {@code
 * correlationId}.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Maps {@code @Valid @RequestBody} validation failures to {@code 400 Bad Request}. */
    @Override
    protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            // Preserve the first validation message if a field violates multiple constraints.
            errors.putIfAbsent(
                    fieldError.getField(), Objects.requireNonNullElse(fieldError.getDefaultMessage(), "Invalid value"));
        }
        ProblemDetail problem = ProblemDetails.validation("Request validation failed", errors);
        return createResponseEntity(problem, headers, status, request);
    }

    /** Maps method-level {@code @Validated} parameter/constraint violations to {@code 400 Bad Request}. */
    @ExceptionHandler(ConstraintViolationException.class)
    ProblemDetail handleConstraintViolation(ConstraintViolationException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getConstraintViolations()
                .forEach(violation ->
                        errors.putIfAbsent(violation.getPropertyPath().toString(), violation.getMessage()));
        ProblemDetail problem = ProblemDetails.validation("Constraint validation failed", errors);
        attachCorrelationId(problem);
        return problem;
    }

    /** Maps query/path parameter type mismatches (e.g. non-numeric int) to {@code 400 Bad Request}. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ProblemDetail handleMethodArgumentTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return ProblemDetails.of(
                HttpStatus.BAD_REQUEST,
                "Invalid Parameter",
                "Invalid value for parameter '" + ex.getName() + "'",
                MDC.get(TracingHeaders.CORRELATION_ID_MDC_KEY));
    }

    /** Rejects syntactically invalid JSON or type mismatches without leaking Jackson internals. */
    @Override
    protected @Nullable ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = ProblemDetails.of(
                HttpStatus.BAD_REQUEST,
                "Malformed Request",
                "Malformed JSON request body",
                MDC.get(TracingHeaders.CORRELATION_ID_MDC_KEY));
        return createResponseEntity(problem, headers, status, request);
    }

    @Override
    protected @Nullable ResponseEntity<Object> handleNoResourceFoundException(
            NoResourceFoundException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = ProblemDetails.of(
                HttpStatus.NOT_FOUND,
                "Resource Not Found",
                Objects.requireNonNullElse(ex.getMessage(), "Requested resource was not found"),
                MDC.get(TracingHeaders.CORRELATION_ID_MDC_KEY));
        return createResponseEntity(problem, headers, status, request);
    }

    /**
     * Ensures every {@link ProblemDetail} emitted by {@link ResponseEntityExceptionHandler} (such
     * as 405 Method Not Allowed, 415 Unsupported Media Type, and missing request parameters) carries
     * Peronella's UTC {@code timestamp} and {@code correlationId}.
     */
    @Override
    protected ResponseEntity<Object> createResponseEntity(
            @Nullable Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        if (body instanceof ProblemDetail problem) {
            Map<String, Object> properties = problem.getProperties();
            if (properties == null || !properties.containsKey(ProblemDetails.TIMESTAMP_PROPERTY)) {
                problem.setProperty(ProblemDetails.TIMESTAMP_PROPERTY, Instant.now());
            }
            attachCorrelationId(problem);
        }
        return super.createResponseEntity(body, headers, statusCode, request);
    }

    /**
     * Catch-all handler for unexpected failures.
     *
     * <p>Logs the full stack trace internally while returning a generic client message so SQL,
     * class names, or internal topology are never exposed externally.
     */
    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnhandledException(Exception ex) {
        log.error("Unhandled exception caught by GlobalExceptionHandler", ex);
        return ProblemDetails.of(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Internal Server Error",
                "An unexpected internal error occurred",
                MDC.get(TracingHeaders.CORRELATION_ID_MDC_KEY));
    }

    private static void attachCorrelationId(ProblemDetail problem) {
        String correlationId = MDC.get(TracingHeaders.CORRELATION_ID_MDC_KEY);
        if (correlationId != null && !correlationId.isBlank()) {
            problem.setProperty(ProblemDetails.CORRELATION_ID_PROPERTY, correlationId);
        }
    }
}
