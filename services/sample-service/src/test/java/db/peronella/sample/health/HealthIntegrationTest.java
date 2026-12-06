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

    @Test
    void openApiSpecIncludesHealthApiAndGlobalPlatformContracts() {
        restTestClient
                .get()
                .uri("/v3/api-docs")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.paths['/api/v1/sample/health'].get.tags[0]")
                .isEqualTo("Health")
                .jsonPath("$.paths['/api/v1/sample/health'].get.summary")
                .isEqualTo("Get sample service health status")
                .jsonPath("$.paths['/api/v1/sample/health'].get.responses['200'].headers['X-Correlation-Id'].$ref")
                .isEqualTo("#/components/headers/CorrelationIdHeader")
                .jsonPath(
                        "$.paths['/api/v1/sample/health'].get.responses['400'].content['application/problem+json'].schema.$ref")
                .isEqualTo("#/components/schemas/ProblemDetail")
                .jsonPath(
                        "$.paths['/api/v1/sample/health'].get.responses['500'].content['application/problem+json'].schema.$ref")
                .isEqualTo("#/components/schemas/ProblemDetail")
                .jsonPath("$.components.schemas.ProblemDetail.properties.correlationId.type")
                .isEqualTo("string")
                .jsonPath("$.components.schemas.HealthResponse.properties.status.example")
                .isEqualTo("UP");
    }
}
