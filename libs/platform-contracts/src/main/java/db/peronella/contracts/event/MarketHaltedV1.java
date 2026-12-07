package db.peronella.contracts.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable event emitted when a market's volatility circuit breaker trips and halts matching.
 */
public record MarketHaltedV1(
        UUID eventId,
        Instant occurredAt,
        String marketSymbol,
        long sequenceNumber,
        String reason,
        long haltDurationMillis)
        implements DomainEvent {

    public static final String EVENT_TYPE = "exchange.market.halted.v1";

    public MarketHaltedV1 {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        Objects.requireNonNull(marketSymbol, "marketSymbol must not be null");
        Objects.requireNonNull(reason, "reason must not be null");

        if (marketSymbol.isBlank()) {
            throw new IllegalArgumentException("marketSymbol must not be blank");
        }
        if (sequenceNumber < 1) {
            throw new IllegalArgumentException("sequenceNumber must be >= 1");
        }
        if (reason.isBlank()) {
            throw new IllegalArgumentException("reason must not be blank");
        }
        if (haltDurationMillis <= 0) {
            throw new IllegalArgumentException("haltDurationMillis must be > 0");
        }
    }

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }
}
