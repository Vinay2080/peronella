package db.peronella.matching.domain;

import db.peronella.contracts.event.OrderSide;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Deterministic commands processed sequentially by a single-market {@link LimitOrderBook}.
 *
 * <p>Callers supply {@code orderId}, {@code marketSeq}, and {@code occurredAt} upfront (never
 * generated inside {@code domain/}) so replaying the WAL reproduces the exact same book state and
 * event IDs.
 */
public sealed interface MatchCommand permits MatchCommand.PlaceOrder, MatchCommand.CancelOrder {

    UUID orderId();

    long marketSeq();

    Instant occurredAt();

    /**
     * Places a new LIMIT or MARKET order on the book.
     *
     * @param orderId unique order ID
     * @param accountId trader account ID (used to block self-trades)
     * @param holdId locked buyer cash ID for BID orders (must be null for ASK sellers)
     * @param side BID (buyer) or ASK (seller)
     * @param orderType LIMIT (matches up to priceMicros then rests) or MARKET (sweeps immediately)
     * @param stpMode self-trade prevention rule when matching an order from the same accountId
     * @param priceMicros limit price in micro-dollars for LIMIT orders (must be 0 for MARKET)
     * @param quantity order size in GPU-hours (must be > 0)
     * @param marketSeq strictly increasing per-market command sequence (>= 1)
     * @param occurredAt deterministic UTC timestamp supplied by the application layer
     */
    record PlaceOrder(
            UUID orderId,
            UUID accountId,
            @Nullable UUID holdId,
            OrderSide side,
            OrderType orderType,
            StpMode stpMode,
            long priceMicros,
            long quantity,
            long marketSeq,
            Instant occurredAt)
            implements MatchCommand {

        public PlaceOrder {
            Objects.requireNonNull(orderId, "orderId must not be null");
            Objects.requireNonNull(accountId, "accountId must not be null");
            Objects.requireNonNull(side, "side must not be null");
            Objects.requireNonNull(orderType, "orderType must not be null");
            Objects.requireNonNull(stpMode, "stpMode must not be null");
            Objects.requireNonNull(occurredAt, "occurredAt must not be null");
            if (side == OrderSide.BID && holdId == null) {
                throw new IllegalArgumentException("BID orders require a non-null holdId");
            }
            if (side == OrderSide.ASK && holdId != null) {
                throw new IllegalArgumentException("ASK orders must not carry a holdId");
            }
            if (quantity <= 0) {
                throw new IllegalArgumentException("quantity must be > 0");
            }
            if (orderType == OrderType.LIMIT) {
                if (priceMicros <= 0) {
                    throw new IllegalArgumentException("LIMIT orders require priceMicros > 0");
                }
                if (priceMicros > Long.MAX_VALUE / quantity) {
                    throw new IllegalArgumentException("priceMicros * quantity exceeds Long.MAX_VALUE");
                }
            } else if (priceMicros != 0) {
                throw new IllegalArgumentException("MARKET orders must have priceMicros == 0");
            }
            if (marketSeq < 1) {
                throw new IllegalArgumentException("marketSeq must be >= 1");
            }
        }
    }

    /**
     * Cancels an open resting order if it is still on the book.
     *
     * @param orderId ID of the resting order to cancel
     * @param marketSeq strictly increasing per-market command sequence (>= 1)
     * @param occurredAt deterministic UTC timestamp supplied by the application layer
     */
    record CancelOrder(UUID orderId, long marketSeq, Instant occurredAt) implements MatchCommand {

        public CancelOrder {
            Objects.requireNonNull(orderId, "orderId must not be null");
            Objects.requireNonNull(occurredAt, "occurredAt must not be null");
            if (marketSeq < 1) {
                throw new IllegalArgumentException("marketSeq must be >= 1");
            }
        }
    }
}
