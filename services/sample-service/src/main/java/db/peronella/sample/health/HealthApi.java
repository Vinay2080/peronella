package db.peronella.sample.health;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;

/**
 * OpenAPI contract for the sample service health endpoints.
 *
 * <p>Kept separate from {@link HealthController} so Swagger annotations never bloat controller
 * implementations. Global {@code 400}/{@code 500} RFC 7807 error responses and the
 * {@code X-Correlation-Id} header are attached automatically by {@code OpenApiConfig}.
 */
@Tag(name = "Health", description = "Sample service health check endpoints")
public interface HealthApi {

    @Operation(
            summary = "Get sample service health status",
            description = "Returns service liveness metadata along with the current UTC timestamp.")
    @ApiResponse(
            responseCode = "200",
            description = "Service is healthy and responding",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = HealthResponse.class)))
    HealthResponse health();
}
