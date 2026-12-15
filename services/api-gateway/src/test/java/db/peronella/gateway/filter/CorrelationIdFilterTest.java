package db.peronella.gateway.filter;

import static org.assertj.core.api.Assertions.assertThat;

import db.peronella.contracts.tracing.TracingHeaders;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CorrelationIdFilterTest {

    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    @Test
    void collapsesDuplicateCorrelationHeadersEvenWhenFirstHeaderIsValid() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/sample/health");
        request.addHeader(TracingHeaders.CORRELATION_ID, "good-first-id");
        request.addHeader(TracingHeaders.CORRELATION_ID, "bad\r\ninjected");
        MockHttpServletResponse response = new MockHttpServletResponse();

        AtomicReference<List<String>> downstreamHeaders = new AtomicReference<>(List.of());
        FilterChain chain = (req, _) -> downstreamHeaders.set(
                Collections.list(((HttpServletRequest) req).getHeaders(TracingHeaders.CORRELATION_ID)));

        filter.doFilter(request, response, chain);

        assertThat(downstreamHeaders.get()).hasSize(1);
        assertThat(downstreamHeaders.get().getFirst()).isEqualTo(response.getHeader(TracingHeaders.CORRELATION_ID));
        assertThat(downstreamHeaders.get().getFirst()).doesNotContain("\r", "\n");
    }
}
