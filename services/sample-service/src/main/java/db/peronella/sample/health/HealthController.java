package db.peronella.sample.health;

import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sample/health")
public class HealthController implements HealthApi {

    private final String applicationName;

    public HealthController(@Value("${spring.application.name:sample-service}") String applicationName) {
        this.applicationName = applicationName;
    }

    @Override
    @GetMapping
    public HealthResponse health() {
        return new HealthResponse("UP", applicationName, Instant.now());
    }
}
