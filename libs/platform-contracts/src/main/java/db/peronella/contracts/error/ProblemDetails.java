package db.peronella.contracts.error;

import java.time.Instant;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/**
 * Factory helpers for standardized RFC 7807 {@link ProblemDetail} HTTP error responses.
 *
 * <p>Standard RFC 7807 members ({@code type}, {@code title}, {@code status}, {@code detail}, {@code
 * instance}) are populated by Spring's {@link ProblemDetail}, while this helper attaches consistent
 * Peronella extension members ({@value #TIMESTAMP_PROPERTY}, {@value #CORRELATION_ID_PROPERTY},
 * and {@value #ERRORS_PROPERTY}) across all microservices.
 */
public final class ProblemDetails {

    /** UTC instant when the error response was constructed. */
    public static final String TIMESTAMP_PROPERTY = "timestamp";

    /** Map of {@code fieldName -> validationMessage} attached on bean/constraint validation errors. */
    public static final String ERRORS_PROPERTY = "errors";

    /** Sanitized {@code X-Correlation-Id} linking the client error back to server/gateway logs. */
    public static final String CORRELATION_ID_PROPERTY = "correlationId";

    private ProblemDetails() {}

    /** Creates an RFC 7807 {@link ProblemDetail} stamped with the current UTC {@code timestamp}. */
    public static ProblemDetail of(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setProperty(TIMESTAMP_PROPERTY, Instant.now());
        return problem;
    }

    /**
     * Creates an RFC 7807 {@link ProblemDetail} and attaches {@code correlationId} when non-blank so
     * clients never see empty/null correlation metadata.
     */
    public static ProblemDetail of(HttpStatus status, String title, String detail, @Nullable String correlationId) {
        ProblemDetail problem = of(status, title, detail);
        if (correlationId != null && !correlationId.isBlank()) {
            problem.setProperty(CORRELATION_ID_PROPERTY, correlationId);
        }
        return problem;
    }

    /**
     * Builds a {@code 400 Bad Request} validation problem payload containing field-level error
     * details under {@value #ERRORS_PROPERTY}.
     */
    public static ProblemDetail validation(String detail, Map<String, String> fieldErrors) {
        ProblemDetail problem = of(HttpStatus.BAD_REQUEST, "Validation Error", detail);
        problem.setProperty(ERRORS_PROPERTY, fieldErrors);
        return problem;
    }
}
