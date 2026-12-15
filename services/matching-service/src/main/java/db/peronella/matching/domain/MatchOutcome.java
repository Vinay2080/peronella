package db.peronella.matching.domain;

import db.peronella.contracts.event.DomainEvent;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable result returned by {@link LimitOrderBook#process(MatchCommand)}.
 *
 * <p>{@code applied} is {@code false} when a {@link MatchCommand.CancelOrder} targets an order
 * that is no longer resting (already filled or cancelled), allowing callers to skip persistence and
 * return a deterministic 409/404 response.
 *
 * @param applied false only when CancelOrder did not find a resting order; true otherwise
 * @param status deterministic order status (for example FILLED, PARTIALLY_FILLED, CANCELED)
 * @param filledQuantity total GPU-hours matched during this order (or previously filled before cancel)
 * @param remainingQuantity unfilled GPU-hours resting, rejected, or cancelled
 * @param events immutable list of TradeExecutedV1 and OrderBookDeltaV1 events in emission order
 * @param releasedHoldIds escrow hold IDs of resting BID orders evicted by cancel or STP maker-cancel
 */
public record MatchOutcome(
        boolean applied,
        OrderStatus status,
        long filledQuantity,
        long remainingQuantity,
        List<DomainEvent> events,
        List<UUID> releasedHoldIds) {

    public MatchOutcome {
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(events, "events must not be null");
        Objects.requireNonNull(releasedHoldIds, "releasedHoldIds must not be null");
        if (filledQuantity < 0) {
            throw new IllegalArgumentException("filledQuantity must be >= 0");
        }
        if (remainingQuantity < 0) {
            throw new IllegalArgumentException("remainingQuantity must be >= 0");
        }
        events = List.copyOf(events);
        releasedHoldIds = List.copyOf(releasedHoldIds);
    }

    /** Outcome returned when a CancelOrder finds no matching resting order on the book. */
    public static MatchOutcome notApplied() {
        return new MatchOutcome(false, OrderStatus.CANCELED, 0L, 0L, List.of(), List.of());
    }
}
