package db.peronella.contracts.error;

import java.time.Instant;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

public final class ProblemDetails {

    public static final String TIMESTAMP_PROPERTY = "timestamp";
    public static final String ERRORS_PROPERTY = "errors";
    public static final String CORRELATION_ID_PROPERTY = "correlationId";

    private ProblemDetails() {}

    public static ProblemDetail of(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setProperty(TIMESTAMP_PROPERTY, Instant.now());
        return problem;
    }

    public static ProblemDetail of(HttpStatus status, String title, String detail, @Nullable String correlationId) {
        ProblemDetail problem = of(status, title, detail);
        if (correlationId != null && !correlationId.isBlank()) {
            problem.setProperty(CORRELATION_ID_PROPERTY, correlationId);
        }
        return problem;
    }

    public static ProblemDetail validation(String detail, Map<String, String> fieldErrors) {
        ProblemDetail problem = of(HttpStatus.BAD_REQUEST, "Validation Error", detail);
        problem.setProperty(ERRORS_PROPERTY, fieldErrors);
        return problem;
    }
}
