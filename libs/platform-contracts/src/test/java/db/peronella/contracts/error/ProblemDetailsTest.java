package db.peronella.contracts.error;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

class ProblemDetailsTest {

    @Test
    void ofPopulatesStandardFieldsAndUtcTimestamp() {
        ProblemDetail problem = ProblemDetails.of(HttpStatus.CONFLICT, "Market Halted", "Volatility limit hit");

        assertEquals(409, problem.getStatus());
        assertEquals("Market Halted", problem.getTitle());
        assertEquals("Volatility limit hit", problem.getDetail());
        Map<String, Object> props = problem.getProperties();
        assertNotNull(props);
        assertInstanceOf(Instant.class, props.get(ProblemDetails.TIMESTAMP_PROPERTY));
        assertFalse(props.containsKey(ProblemDetails.CORRELATION_ID_PROPERTY));
    }

    @Test
    void ofAttachesCorrelationIdOnlyWhenNonBlank() {
        ProblemDetail withId = ProblemDetails.of(HttpStatus.NOT_FOUND, "Not Found", "Missing", "corr-123");
        ProblemDetail withBlank = ProblemDetails.of(HttpStatus.NOT_FOUND, "Not Found", "Missing", "   ");
        ProblemDetail withNull = ProblemDetails.of(HttpStatus.NOT_FOUND, "Not Found", "Missing", null);

        assertNotNull(withId.getProperties());
        assertEquals("corr-123", withId.getProperties().get(ProblemDetails.CORRELATION_ID_PROPERTY));
        assertNotNull(withBlank.getProperties());
        assertFalse(withBlank.getProperties().containsKey(ProblemDetails.CORRELATION_ID_PROPERTY));
        assertNotNull(withNull.getProperties());
        assertFalse(withNull.getProperties().containsKey(ProblemDetails.CORRELATION_ID_PROPERTY));
    }

    @Test
    void validationSetsBadRequestStatusTitleAndFieldErrors() {
        Map<String, String> fieldErrors = Map.of("quantity", "must be greater than 0");
        ProblemDetail problem = ProblemDetails.validation("Request validation failed", fieldErrors);

        assertEquals(400, problem.getStatus());
        assertEquals("Validation Error", problem.getTitle());
        assertEquals("Request validation failed", problem.getDetail());
        assertNotNull(problem.getProperties());
        assertEquals(fieldErrors, problem.getProperties().get(ProblemDetails.ERRORS_PROPERTY));
        assertInstanceOf(Instant.class, problem.getProperties().get(ProblemDetails.TIMESTAMP_PROPERTY));
    }
}
