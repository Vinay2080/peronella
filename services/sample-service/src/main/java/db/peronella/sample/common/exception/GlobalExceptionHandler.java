package db.peronella.sample.common.exception;

import db.peronella.contracts.error.ProblemDetails;
import db.peronella.contracts.tracing.TracingHeaders;
import jakarta.validation.ConstraintViolationException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Centralized HTTP exception translator producing RFC 7807 {@link ProblemDetail} payloads for
 * {@code sample-service}.
 *
 * <p>All endpoints rely on this single advice (enforced by ArchUnit) so validation failures, bad
 * JSON payloads, missing routes, and unexpected errors return one predictable JSON contract tagged
 * with the request's {@code correlationId} from MDC.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Maps {@code @Valid @RequestBody} validation failures to {@code 400 Bad Request}. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail handleMethodArgumentNotValid(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            // Preserve the first validation message if a field violates multiple constraints.
            errors.putIfAbsent(
                    fieldError.getField(), Objects.requireNonNullElse(fieldError.getDefaultMessage(), "Invalid value"));
        }
        ProblemDetail problem = ProblemDetails.validation("Request validation failed", errors);
        attachCorrelationId(problem);
        return problem;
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

    /** Rejects syntactically invalid JSON or type mismatches without leaking Jackson internals. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ProblemDetail handleHttpMessageNotReadable(HttpMessageNotReadableException ex) {
        return ProblemDetails.of(
                HttpStatus.BAD_REQUEST,
                "Malformed Request",
                "Malformed JSON request body",
                MDC.get(TracingHeaders.CORRELATION_ID_MDC_KEY));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ProblemDetail handleNoResourceFound(NoResourceFoundException ex) {
        return ProblemDetails.of(
                HttpStatus.NOT_FOUND,
                "Resource Not Found",
                Objects.requireNonNullElse(ex.getMessage(), "Requested resource was not found"),
                MDC.get(TracingHeaders.CORRELATION_ID_MDC_KEY));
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
