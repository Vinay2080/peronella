package db.peronella.contracts.tracing;

public final class TracingHeaders {

    public static final String CORRELATION_ID = "X-Correlation-Id";
    public static final String TRACE_PARENT = "traceparent";
    public static final String TRACE_STATE = "tracestate";
    public static final String TRACE_ID_MDC_KEY = "traceId";
    public static final String CORRELATION_ID_MDC_KEY = "correlationId";

    private TracingHeaders() {
    }
}
