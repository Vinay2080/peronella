package db.peronella.matching.domain;

import db.peronella.contracts.event.OrderSide;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * One waiting LIMIT order inside a {@link PriceLevelQueue} line (for example, one seller at $70).
 *
 * <p>Keeping prev, next, and ownerQueue directly on each order lets HashMap cancel any order in
 * O(1) without scanning the line or creating extra wrapper objects.
 *
 * <p>Mutable fields are private: outside layers can only read order facts, while PriceLevelQueue
 * updates links and remainingQuantity safely inside domain/.
 */
public final class OrderNode {

    private final UUID orderId;
    private final UUID accountId;
    private final @Nullable UUID holdId;
    private final OrderSide side;
    private final long priceMicros;
    private final long originalQuantity;

    private long remainingQuantity;
    private @Nullable OrderNode prev;
    private @Nullable OrderNode next;
    private @Nullable PriceLevelQueue ownerQueue;

    /**
     * Creates an unattached order node with remainingQuantity equal to originalQuantity.
     *
     * @param orderId unique order ID
     * @param accountId account ID of the trader (used to block self-trades)
     * @param holdId locked buyer cash ID for BID orders (null for ASK sellers)
     * @param side BID (buyer) or ASK (seller)
     * @param priceMicros limit price in micro-dollars ($1.00 = 1_000_000; must be > 0)
     * @param originalQuantity starting order size in GPU-hours (must be > 0)
     */
    public OrderNode(
            UUID orderId,
            UUID accountId,
            @Nullable UUID holdId,
            OrderSide side,
            long priceMicros,
            long originalQuantity) {
        this.orderId = Objects.requireNonNull(orderId, "orderId must not be null");
        this.accountId = Objects.requireNonNull(accountId, "accountId must not be null");
        this.side = Objects.requireNonNull(side, "side must not be null");
        if (side == OrderSide.BID && holdId == null) {
            throw new IllegalArgumentException("BID orders require a non-null holdId");
        }
        if (side == OrderSide.ASK && holdId != null) {
            throw new IllegalArgumentException("ASK orders must not carry a holdId");
        }
        if (priceMicros <= 0) {
            throw new IllegalArgumentException("priceMicros must be > 0");
        }
        if (originalQuantity <= 0) {
            throw new IllegalArgumentException("originalQuantity must be > 0");
        }
        // Fail fast at admission so partial/fulfills can never overflow TradeExecutedV1 notional.
        if (priceMicros > Long.MAX_VALUE / originalQuantity) {
            throw new IllegalArgumentException("priceMicros * originalQuantity exceeds Long.MAX_VALUE");
        }
        this.holdId = holdId;
        this.priceMicros = priceMicros;
        this.originalQuantity = originalQuantity;
        this.remainingQuantity = originalQuantity;
    }

    public UUID orderId() {
        return orderId;
    }

    public UUID accountId() {
        return accountId;
    }

    public @Nullable UUID holdId() {
        return holdId;
    }

    public OrderSide side() {
        return side;
    }

    public long priceMicros() {
        return priceMicros;
    }

    public long originalQuantity() {
        return originalQuantity;
    }

    public long remainingQuantity() {
        return remainingQuantity;
    }

    public boolean isAttached() {
        return ownerQueue != null;
    }

    @Nullable PriceLevelQueue ownerQueue() {
        return ownerQueue;
    }

    @Nullable OrderNode prev() {
        return prev;
    }

    @Nullable OrderNode next() {
        return next;
    }

    void attachAtTail(PriceLevelQueue queue, @Nullable OrderNode newPrev) {
        if (this.ownerQueue != null) {
            throw new IllegalStateException("OrderNode " + orderId + " is already attached to a PriceLevelQueue");
        }
        this.ownerQueue = Objects.requireNonNull(queue, "queue must not be null");
        this.prev = newPrev;
        this.next = null;
    }

    void setPrev(@Nullable OrderNode newPrev) {
        this.prev = newPrev;
    }

    void setNext(@Nullable OrderNode newNext) {
        this.next = newNext;
    }

    void detach() {
        this.prev = null;
        this.next = null;
        this.ownerQueue = null;
    }

    void decrementRemaining(long fillQuantity) {
        if (fillQuantity <= 0 || fillQuantity > remainingQuantity) {
            throw new IllegalArgumentException(
                    "fillQuantity must be in [1, " + remainingQuantity + "], got " + fillQuantity);
        }
        this.remainingQuantity = Math.subtractExact(this.remainingQuantity, fillQuantity);
    }
}
