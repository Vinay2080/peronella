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
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String existing = request.getHeader(TracingHeaders.CORRELATION_ID);
        String correlationId = (existing != null && !existing.isBlank())
                ? existing
                : UUID.randomUUID().toString();

        response.setHeader(TracingHeaders.CORRELATION_ID, correlationId);
        MDC.put(TracingHeaders.CORRELATION_ID_MDC_KEY, correlationId);
        try {
            HttpServletRequest wrappedRequest = (existing != null && !existing.isBlank())
                    ? request
                    : new CorrelationIdRequestWrapper(request, correlationId);
            filterChain.doFilter(wrappedRequest, response);
        } finally {
            MDC.remove(TracingHeaders.CORRELATION_ID_MDC_KEY);
        }
    }

    private static final class CorrelationIdRequestWrapper extends HttpServletRequestWrapper {

        private final String correlationId;

        private CorrelationIdRequestWrapper(HttpServletRequest request, String correlationId) {
            super(request);
            this.correlationId = correlationId;
        }

        @Override
        public String getHeader(String name) {
            if (TracingHeaders.CORRELATION_ID.equalsIgnoreCase(name)) {
                return correlationId;
            }
            return super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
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
