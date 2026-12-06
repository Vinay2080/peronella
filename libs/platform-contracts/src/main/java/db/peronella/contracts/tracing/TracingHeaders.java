package db.peronella.contracts.tracing;

import java.util.UUID;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Shared HTTP tracing header and SLF4J MDC key constants used across all Peronella services.
 *
 * <p><b>Why both {@code X-Correlation-Id} and W3C {@code traceparent}?</b>
 *
 * <ul>
 *   <li>{@value #CORRELATION_ID}: client/caller-facing request ID echoed back in HTTP responses and
 *       RFC 7807 {@code ProblemDetail} payloads for fast support debugging.
 *   <li>{@value #TRACE_PARENT} / {@value #TRACE_STATE}: W3C Trace Context headers managed by
 *       OpenTelemetry for distributed span linking across hops.
 * </ul>
 */
public final class TracingHeaders {

    /** Inbound/outbound correlation header propagated from API Gateway to downstream services. */
    public static final String CORRELATION_ID = "X-Correlation-Id";

    /** W3C Trace Context header carrying {@code version-traceId-spanId-flags}. */
    public static final String TRACE_PARENT = "traceparent";

    /** W3C Trace Context vendor-specific state header. */
    public static final String TRACE_STATE = "tracestate";

    /** SLF4J MDC key holding the active OpenTelemetry trace ID for structured ECS logs. */
    public static final String TRACE_ID_MDC_KEY = "traceId";

    /** SLF4J MDC key holding the sanitized {@value #CORRELATION_ID} value for log correlation. */
    public static final String CORRELATION_ID_MDC_KEY = "correlationId";

    // Strict allowlist prevents HTTP response-splitting / header injection (CWE-113) and log forging
    // from untrusted client-supplied header values containing CR/LF, control chars, or oversized strings.
    private static final Pattern SAFE_CORRELATION_ID_PATTERN = Pattern.compile("^[A-Za-z0-9._:-]{1,128}$");

    private TracingHeaders() {}

    /**
     * Validates an incoming {@value #CORRELATION_ID} header against {@link
     * #SAFE_CORRELATION_ID_PATTERN}, generating a fresh UUID if missing, blank, or unsafe.
     *
     * <p>Every edge filter must pass raw client headers through this method before echoing them onto
     * HTTP responses or writing them to MDC logs.
     */
    public static String resolveCorrelationId(@Nullable String incomingCorrelationId) {
        if (incomingCorrelationId != null
                && SAFE_CORRELATION_ID_PATTERN.matcher(incomingCorrelationId).matches()) {
            return incomingCorrelationId;
        }
        return UUID.randomUUID().toString();
    }
}
