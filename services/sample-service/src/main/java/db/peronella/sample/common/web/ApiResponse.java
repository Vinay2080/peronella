package db.peronella.sample.common.web;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * Standard envelope for single-resource or command responses that require a server-generated UTC
 * timestamp alongside the payload.
 */
@Schema(description = "Standard API response envelope with UTC timestamp")
public record ApiResponse<T>(
        @Schema(description = "Primary response payload") T data,

        @Schema(description = "Response timestamp in UTC", example = "2026-12-06T09:15:00Z")
        Instant timestamp) {

    public static <T> ApiResponse<T> of(T data) {
        return new ApiResponse<>(data, Instant.now());
    }
}
