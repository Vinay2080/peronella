package db.peronella.contracts.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable event emitted when a bid and ask match in {@code matching-service}.
 *
 * <p>All monetary fields use fixed-point micro-dollars ({@code $1.00 = 1_000_000} micros) to avoid
 * floating-point rounding drift across matching and double-entry settlement. {@code
 * totalNotionalMicros} is verified via {@link Math#multiplyExact(long, long)} at construction time.
 *
 * <p>Consumers must deduplicate by {@link #eventId()} and order per-market processing by {@link
 * #sequenceNumber()}. End-to-end {@code X-Correlation-Id} and W3C {@code traceparent} travel in
 * Kafka record headers alongside this payload.
 */
public record TradeExecutedV1(
        UUID eventId,
        Instant occurredAt,
        UUID tradeId,
        String marketSymbol,
        long sequenceNumber,
        UUID makerOrderId,
        UUID takerOrderId,
        UUID makerAccountId,
        UUID takerAccountId,
        UUID holdId,
        long priceMicros,
        long quantity,
        long totalNotionalMicros)
        implements DomainEvent {

    public static final String EVENT_TYPE = "exchange.trade.executed.v1";

    public TradeExecutedV1 {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        Objects.requireNonNull(tradeId, "tradeId must not be null");
        Objects.requireNonNull(marketSymbol, "marketSymbol must not be null");
        Objects.requireNonNull(makerOrderId, "makerOrderId must not be null");
        Objects.requireNonNull(takerOrderId, "takerOrderId must not be null");
        Objects.requireNonNull(makerAccountId, "makerAccountId must not be null");
        Objects.requireNonNull(takerAccountId, "takerAccountId must not be null");
        Objects.requireNonNull(holdId, "holdId must not be null");

        if (marketSymbol.isBlank()) {
            throw new IllegalArgumentException("marketSymbol must not be blank");
        }
        if (sequenceNumber < 1) {
            throw new IllegalArgumentException("sequenceNumber must be >= 1");
        }
        if (makerOrderId.equals(takerOrderId)) {
            throw new IllegalArgumentException("makerOrderId and takerOrderId must be distinct");
        }
        if (makerAccountId.equals(takerAccountId)) {
            throw new IllegalArgumentException("makerAccountId and takerAccountId must be distinct (STP invariant)");
        }
        if (priceMicros <= 0) {
            throw new IllegalArgumentException("priceMicros must be > 0");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be > 0");
        }
        long expectedNotional = Math.multiplyExact(priceMicros, quantity);
        if (totalNotionalMicros != expectedNotional) {
            throw new IllegalArgumentException("totalNotionalMicros must equal priceMicros * quantity");
        }
    }

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }
}
