package db.peronella.sample.common.web;

import db.peronella.contracts.tracing.TracingHeaders;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Propagates {@value TracingHeaders#CORRELATION_ID} into SLF4J MDC and the HTTP response for
 * {@code sample-service}.
 *
 * <p>Re-validates incoming headers via {@link TracingHeaders#resolveCorrelationId(String)} even
 * though the API Gateway already sanitizes at the edge, protecting the service when called
 * directly in local dev or service-to-service traffic.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdMdcFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String correlationId = TracingHeaders.resolveCorrelationId(request.getHeader(TracingHeaders.CORRELATION_ID));

        response.setHeader(TracingHeaders.CORRELATION_ID, correlationId);
        // Bind correlationId before MVC/JPA work runs so ECS JSON logs and ProblemDetails capture it.
        MDC.put(TracingHeaders.CORRELATION_ID_MDC_KEY, correlationId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            // Always clear MDC on exit to avoid cross-request contamination when threads are reused.
            MDC.remove(TracingHeaders.CORRELATION_ID_MDC_KEY);
        }
    }
}
