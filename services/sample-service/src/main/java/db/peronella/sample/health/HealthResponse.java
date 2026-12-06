package db.peronella.sample.health;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "Service health check response payload")
public record HealthResponse(
        @Schema(description = "Operational health status", example = "UP")
        String status,

        @Schema(description = "Spring application identifier", example = "sample-service")
        String service,

        @Schema(description = "Response generation timestamp in UTC", example = "2026-12-06T09:15:00Z")
        Instant timestamp) {}
