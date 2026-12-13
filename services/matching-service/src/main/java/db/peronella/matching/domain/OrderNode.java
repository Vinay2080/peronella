package db.peronella.matching.domain;

import db.peronella.contracts.event.OrderSide;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Resting limit-order node inside a {@link PriceLevelQueue} intrusive doubly-linked list.
 *
 * <p>Storing {@code prev}, {@code next}, and {@code ownerQueue} directly on the order node allows the
 * matching engine's {@code HashMap<UUID, OrderNode>} index to unlink any canceled order in {@code
 * O(1)} without scanning the price queue or allocating wrapper list nodes.
 *
 * <p><strong>Encapsulation invariant:</strong> Mutable pointer and quantity fields are {@code
 * private}. External layers can only inspect immutable order metadata and remaining quantity; only
 * package-private methods called by {@link PriceLevelQueue} may attach, relink, detach, or
 * decrement quantities using {@link Math#subtractExact(long, long)}.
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
     * Creates a detached resting order node with {@code remainingQuantity == originalQuantity}.
     *
     * @param orderId unique order identifier
     * @param accountId submitting account identifier (used for Self-Trade Prevention checks)
     * @param holdId buyer escrow hold ID (non-null for {@link OrderSide#BID} holds; {@code null} for
     *     {@link OrderSide#ASK} offers)
     * @param side order side ({@code BID} or {@code ASK})
     * @param priceMicros positive limit price in fixed-point micro-dollars ({@code $1.00 = 1_000_000})
     * @param originalQuantity positive order quantity in GPU-hours / contract units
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
        this.holdId = holdId;
        this.side = Objects.requireNonNull(side, "side must not be null");
        if (priceMicros <= 0) {
            throw new IllegalArgumentException("priceMicros must be > 0");
        }
        if (originalQuantity <= 0) {
            throw new IllegalArgumentException("originalQuantity must be > 0");
        }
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
