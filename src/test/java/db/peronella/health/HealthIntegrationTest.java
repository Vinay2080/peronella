package db.peronella.health;

import static org.assertj.core.api.Assertions.assertThat;

import db.peronella.BaseIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient;

@AutoConfigureRestTestClient
class HealthIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private RestTestClient restTestClient;

    @Test
    void healthEndpointReturnsUpStatusAgainstRealDatabaseContext() {
        HealthResponse response = restTestClient
                .get()
                .uri("/api/v1/health")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(HealthResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(response).isNotNull();
        assertThat(response.status()).isEqualTo("UP");
        assertThat(response.service()).isEqualTo("peronella");
        assertThat(response.timestamp()).isNotNull();
    }
}
