package db.peronella.sample.health;

import static org.assertj.core.api.Assertions.assertThat;

import db.peronella.contracts.tracing.TracingHeaders;
import db.peronella.sample.BaseIntegrationTest;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient;

@AutoConfigureRestTestClient
@AutoConfigureMetrics
class HealthIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private RestTestClient restTestClient;

    @Test
    void healthEndpointReturnsUpStatusWithDatabaseContextAndUtcTimestamp() {
        String correlationId = "corr-sample-test-001";

        restTestClient
                .get()
                .uri("/api/v1/sample/health")
                .header(TracingHeaders.CORRELATION_ID, correlationId)
                .exchange()
                .expectStatus()
                .isOk()
                .expectHeader()
                .valueEquals(TracingHeaders.CORRELATION_ID, correlationId)
                .expectBody()
                .jsonPath("$.status")
                .isEqualTo("UP")
                .jsonPath("$.service")
                .isEqualTo("sample-service")
                .jsonPath("$.timestamp")
                .value(value -> {
                    assertThat(value).isInstanceOf(String.class);
                    String rawTimestamp = (String) value;
                    assertThat(rawTimestamp).endsWith("Z");
                    assertThat(Instant.parse(rawTimestamp)).isNotNull();
                });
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
}
