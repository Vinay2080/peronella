package db.peronella.contracts.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Base contract for immutable domain events published across Peronella services.
 *
 * <p>Implementations must be Java {@code record}s with additive-only schema evolution so
 * consumers can safely deduplicate by {@link #eventId()} and route by {@link #eventType()}.
 */
public interface DomainEvent {

    /** Globally unique event identifier used by consumers for idempotent deduplication. */
    UUID eventId();

    /** UTC timestamp recording when the domain state transition occurred. */
    Instant occurredAt();

    /** Stable, versioned event discriminator (e.g. {@code "sample.created.v1"}). */
    String eventType();
}
