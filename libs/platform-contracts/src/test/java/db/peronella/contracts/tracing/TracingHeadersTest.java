package db.peronella.contracts.tracing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class TracingHeadersTest {

    @Test
    void resolveCorrelationIdKeepsValidCorrelationId() {
        String valid = "corr-gateway_test:001.abc";

        assertEquals(valid, TracingHeaders.resolveCorrelationId(valid));
    }

    @Test
    void resolveCorrelationIdReplacesBlankOrCrLfInjectedValuesWithUuid() {
        String fromNull = TracingHeaders.resolveCorrelationId(null);
        String fromBlank = TracingHeaders.resolveCorrelationId("   ");
        String fromCrLf = TracingHeaders.resolveCorrelationId("abc\r\nSet-Cookie: evil=1");
        String fromTooLong = TracingHeaders.resolveCorrelationId("a".repeat(129));

        assertNotNull(UUID.fromString(fromNull));
        assertNotNull(UUID.fromString(fromBlank));
        assertNotNull(UUID.fromString(fromCrLf));
        assertNotNull(UUID.fromString(fromTooLong));
    }
}
