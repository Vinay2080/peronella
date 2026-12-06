package db.peronella.sample.common.web;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import org.springframework.data.domain.Page;

/**
 * Stable pagination DTO decoupling public API JSON from Spring Data's internal {@link Page}
 * serialization structure (which Spring warns can change across Boot versions).
 */
@Schema(description = "Paginated list response")
public record PageResponse<T>(
        @Schema(description = "Items on the current page") List<T> content,

        @Schema(description = "Zero-based current page index", example = "0")
        int page,

        @Schema(description = "Requested page size", example = "20")
        int size,

        @Schema(description = "Total matching items across all pages", example = "42")
        long totalElements,

        @Schema(description = "Total available pages", example = "3")
        int totalPages,

        @Schema(description = "True when this is the first page")
        boolean first,

        @Schema(description = "True when this is the last page")
        boolean last) {

    public PageResponse {
        // Defensive immutable copy prevents callers from mutating the backing list after creation.
        content = List.copyOf(content);
    }

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast());
    }
}
