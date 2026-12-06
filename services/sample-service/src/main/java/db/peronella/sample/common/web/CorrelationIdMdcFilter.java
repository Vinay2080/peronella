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

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdMdcFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String correlationId = TracingHeaders.resolveCorrelationId(request.getHeader(TracingHeaders.CORRELATION_ID));

        response.setHeader(TracingHeaders.CORRELATION_ID, correlationId);
        MDC.put(TracingHeaders.CORRELATION_ID_MDC_KEY, correlationId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(TracingHeaders.CORRELATION_ID_MDC_KEY);
        }
    }
}
