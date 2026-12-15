package db.peronella.gateway.filter;

import db.peronella.contracts.tracing.TracingHeaders;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Gateway edge filter guaranteeing every inbound and outbound HTTP exchange carries a safe {@value
 * TracingHeaders#CORRELATION_ID}.
 *
 * <p><b>Why this lives at {@link Ordered#HIGHEST_PRECEDENCE}:</b> runs before routing, metrics, and
 * security filters so every log line emitted during gateway processing includes {@code
 * correlationId} in MDC and every downstream microservice receives the sanitized header.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        List<String> incomingValues = Collections.list(request.getHeaders(TracingHeaders.CORRELATION_ID));
        String existing = incomingValues.size() == 1 ? incomingValues.getFirst() : null;
        // Reject missing, duplicate, or unsafe values (e.g., CR/LF header-injection attempts) before propagating.
        String correlationId = TracingHeaders.resolveCorrelationId(existing);

        response.setHeader(TracingHeaders.CORRELATION_ID, correlationId);
        MDC.put(TracingHeaders.CORRELATION_ID_MDC_KEY, correlationId);
        try {
            // Servlet requests are read-only; wrap unless exactly one clean header already matches.
            boolean singleMatchingHeader = incomingValues.size() == 1 && correlationId.equals(existing);
            HttpServletRequest wrappedRequest =
                    singleMatchingHeader ? request : new CorrelationIdRequestWrapper(request, correlationId);
            filterChain.doFilter(wrappedRequest, response);
        } finally {
            // Mandatory on pooled/virtual threads so correlation IDs never leak to unrelated requests.
            MDC.remove(TracingHeaders.CORRELATION_ID_MDC_KEY);
        }
    }

    /** Overrides read-only Servlet request headers to expose the resolved correlation ID downstream. */
    private static final class CorrelationIdRequestWrapper extends HttpServletRequestWrapper {

        private final String correlationId;

        private CorrelationIdRequestWrapper(HttpServletRequest request, String correlationId) {
            super(request);
            this.correlationId = correlationId;
        }

        @Override
        public @Nullable String getHeader(String name) {
            if (TracingHeaders.CORRELATION_ID.equalsIgnoreCase(name)) {
                return correlationId;
            }
            return super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            // Gateway header forwarding inspects getHeaders() + getHeaderNames(), not just getHeader().
            if (TracingHeaders.CORRELATION_ID.equalsIgnoreCase(name)) {
                return Collections.enumeration(List.of(correlationId));
            }
            return super.getHeaders(name);
        }

        @Override
        public Enumeration<String> getHeaderNames() {
            List<String> names = Collections.list(super.getHeaderNames());
            if (names.stream().noneMatch(TracingHeaders.CORRELATION_ID::equalsIgnoreCase)) {
                names.add(TracingHeaders.CORRELATION_ID);
            }
            return Collections.enumeration(names);
        }
    }
}
