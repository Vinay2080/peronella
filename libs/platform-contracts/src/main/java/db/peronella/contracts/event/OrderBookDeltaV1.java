package db.peronella.contracts.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Aggregated L2 price-level delta emitted by {@code matching-service} for CQRS market-data
 * projections.
 *
 * <p>Emits the authoritative post-transition {@link #newTotalQuantityAtLevel()} at a price level
 * (with {@code 0} removing the level) rather than private order IDs, keeping public order-book
 * streams idempotent per monotonic {@link #sequenceNumber()} and free of private order metadata.
 */
public record OrderBookDeltaV1(
        UUID eventId,
        Instant occurredAt,
        String marketSymbol,
        long sequenceNumber,
        OrderSide side,
        long priceMicros,
        long newTotalQuantityAtLevel)
        implements DomainEvent {

    public static final String EVENT_TYPE = "exchange.orderbook.delta.v1";

    public OrderBookDeltaV1 {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        Objects.requireNonNull(marketSymbol, "marketSymbol must not be null");
        Objects.requireNonNull(side, "side must not be null");

        if (marketSymbol.isBlank()) {
            throw new IllegalArgumentException("marketSymbol must not be blank");
        }
        if (sequenceNumber < 1) {
            throw new IllegalArgumentException("sequenceNumber must be >= 1");
        }
        if (priceMicros <= 0) {
            throw new IllegalArgumentException("priceMicros must be > 0");
        }
        if (newTotalQuantityAtLevel < 0) {
            throw new IllegalArgumentException("newTotalQuantityAtLevel must be >= 0");
        }
    }

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }
}
