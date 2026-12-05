package db.peronella.sample.health;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sample/health")
@Tag(name = "Health", description = "Sample service health check endpoints")
public class HealthController {

    private final String applicationName;

    public HealthController(@Value("${spring.application.name:sample-service}") String applicationName) {
        this.applicationName = applicationName;
    }

    @GetMapping
    @Operation(summary = "Get sample service health status")
    public HealthResponse health() {
        return new HealthResponse("UP", applicationName, Instant.now());
    }
}
