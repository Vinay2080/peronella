package db.peronella.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import db.peronella.contracts.tracing.TracingHeaders;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@AutoConfigureMetrics
@AutoConfigureTracing
class ApiGatewayRoutingTest {

    private static final AtomicReference<String> CAPTURED_PATH = new AtomicReference<>();
    private static final AtomicReference<String> CAPTURED_CORRELATION_ID = new AtomicReference<>();
    private static final AtomicReference<List<String>> CAPTURED_CORRELATION_HEADERS = new AtomicReference<>(List.of());
    private static final AtomicReference<String> CAPTURED_TRACEPARENT = new AtomicReference<>();
    private static final HttpServer DOWNSTREAM_STUB = startDownstreamStub();

    @Autowired
    private RestTestClient restTestClient;

    @DynamicPropertySource
    static void registerGatewayRoute(DynamicPropertyRegistry registry) {
        int port = DOWNSTREAM_STUB.getAddress().getPort();
        registry.add("SAMPLE_SERVICE_URL", () -> "http://localhost:" + port);
    }

    @AfterAll
    static void stopStub() {
        DOWNSTREAM_STUB.stop(0);
    }

    @Test
    void routesSampleHealthAndPropagatesTraceAndCorrelationHeaders() {
        String incomingCorrelationId = "corr-gateway-test-123";

        restTestClient
                .get()
                .uri("/api/v1/sample/health")
                .header(TracingHeaders.CORRELATION_ID, incomingCorrelationId)
                .exchange()
                .expectStatus()
                .isOk()
                .expectHeader()
                .valueEquals(TracingHeaders.CORRELATION_ID, incomingCorrelationId)
                .expectBody()
                .jsonPath("$.status")
                .isEqualTo("UP")
                .jsonPath("$.service")
                .isEqualTo("sample-service");

        assertThat(CAPTURED_PATH.get()).isEqualTo("/api/v1/sample/health");
        assertThat(CAPTURED_CORRELATION_ID.get()).isEqualTo(incomingCorrelationId);
        assertThat(CAPTURED_CORRELATION_HEADERS.get()).containsExactly(incomingCorrelationId);
        assertThat(CAPTURED_TRACEPARENT.get()).isNotBlank();
    }

    @Test
    void generatesSanitizesAndDeduplicatesCorrelationIdHeadersBeforeForwarding() {
        restTestClient
                .get()
                .uri("/api/v1/sample/health")
                .exchange()
                .expectStatus()
                .isOk()
                .expectHeader()
                .value(TracingHeaders.CORRELATION_ID, value -> assertThat(value).isNotBlank());

        assertThat(CAPTURED_CORRELATION_HEADERS.get()).hasSize(1);

        String unsafeCorrelationId = "bad value with spaces!";
        restTestClient
                .get()
                .uri("/api/v1/sample/health")
                .header(TracingHeaders.CORRELATION_ID, unsafeCorrelationId)
                .exchange()
                .expectStatus()
                .isOk()
                .expectHeader()
                .value(TracingHeaders.CORRELATION_ID, value -> assertThat(value).isNotEqualTo(unsafeCorrelationId));

        assertThat(CAPTURED_CORRELATION_HEADERS.get()).hasSize(1);
        assertThat(CAPTURED_CORRELATION_HEADERS.get().getFirst()).isNotEqualTo(unsafeCorrelationId);

        restTestClient
                .get()
                .uri("/api/v1/sample/health")
                .headers(headers ->
                        headers.addAll(TracingHeaders.CORRELATION_ID, List.of("good-id-1", "injected-second-id")))
                .exchange()
                .expectStatus()
                .isOk();

        assertThat(CAPTURED_CORRELATION_HEADERS.get()).hasSize(1);
    }

    @Test
    void actuatorProbesAndPrometheusEndpointAreUp() {
        restTestClient
                .get()
                .uri("/actuator/health/liveness")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.status")
                .isEqualTo("UP");

        restTestClient
                .get()
                .uri("/actuator/health/readiness")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.status")
                .isEqualTo("UP");

        restTestClient
                .get()
                .uri("/actuator/prometheus")
                .exchange()
                .expectStatus()
                .isOk();
    }

    private static HttpServer startDownstreamStub() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
            server.createContext("/api/v1/sample/health", exchange -> {
                CAPTURED_PATH.set(exchange.getRequestURI().getPath());
                List<String> correlationHeaders =
                        exchange.getRequestHeaders().getOrDefault(TracingHeaders.CORRELATION_ID, List.of());
                CAPTURED_CORRELATION_HEADERS.set(List.copyOf(correlationHeaders));
                CAPTURED_CORRELATION_ID.set(correlationHeaders.isEmpty() ? null : correlationHeaders.getFirst());
                CAPTURED_TRACEPARENT.set(exchange.getRequestHeaders().getFirst(TracingHeaders.TRACE_PARENT));

                byte[] body = "{\"status\":\"UP\",\"service\":\"sample-service\"}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(body);
                }
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to start downstream HTTP stub", e);
        }
    }
}
