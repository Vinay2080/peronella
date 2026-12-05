package db.peronella.sample.health;

import static org.assertj.core.api.Assertions.assertThat;

import db.peronella.sample.BaseIntegrationTest;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient;

@AutoConfigureRestTestClient
class HealthIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private RestTestClient restTestClient;

    @Test
    void healthEndpointReturnsUpStatusWithDatabaseContextAndUtcTimestamp() {
        restTestClient
                .get()
                .uri("/api/v1/sample/health")
                .exchange()
                .expectStatus()
                .isOk()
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
}
