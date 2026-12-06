package db.peronella.contracts.tracing;

import java.util.UUID;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

public final class TracingHeaders {

    public static final String CORRELATION_ID = "X-Correlation-Id";
    public static final String TRACE_PARENT = "traceparent";
    public static final String TRACE_STATE = "tracestate";
    public static final String TRACE_ID_MDC_KEY = "traceId";
    public static final String CORRELATION_ID_MDC_KEY = "correlationId";

    private static final Pattern SAFE_CORRELATION_ID_PATTERN = Pattern.compile("^[A-Za-z0-9._:-]{1,128}$");

    private TracingHeaders() {}

    public static String resolveCorrelationId(@Nullable String incomingCorrelationId) {
        if (incomingCorrelationId != null
                && SAFE_CORRELATION_ID_PATTERN.matcher(incomingCorrelationId).matches()) {
            return incomingCorrelationId;
        }
        return UUID.randomUUID().toString();
    }
}
