package db.peronella.matching.domain;

import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Single price-level FIFO queue backed by an intrusive doubly-linked list of {@link OrderNode}s.
 *
 * <p>All operations — {@link #append(OrderNode)}, {@link #remove(OrderNode)}, {@link #peekHead()},
 * and {@link #decrementHead(long)} — execute in strict {@code O(1)} time without wrapper node
 * allocations, while maintaining exact aggregated {@link #totalQuantity()} via {@link
 * Math#addExact(long, long)} and {@link Math#subtractExact(long, long)}.
 *
 * <p><strong>Concurrency &amp; Encapsulation invariant:</strong> Not thread-safe on its own; mutated
 * exclusively by the single-writer per-market matching thread via package-private queue operations
 * inside {@code db.peronella.matching.domain}.
 */
public final class PriceLevelQueue {

    private final long priceMicros;
    private @Nullable OrderNode head;
    private @Nullable OrderNode tail;
    private int size;
    private long totalQuantity;

    /**
     * Creates an empty FIFO queue for a single positive price level.
     *
     * @param priceMicros limit price shared by every order in this queue ({@code > 0})
     */
    public PriceLevelQueue(long priceMicros) {
        if (priceMicros <= 0) {
            throw new IllegalArgumentException("priceMicros must be > 0");
        }
        this.priceMicros = priceMicros;
    }

    public long priceMicros() {
        return priceMicros;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public int size() {
        return size;
    }

    public long totalQuantity() {
        return totalQuantity;
    }

    @Nullable OrderNode peekHead() {
        return head;
    }

    /**
     * Appends a detached order node to the tail of this queue in {@code O(1)} time.
     *
     * <p>Validates price match, positive remaining quantity, non-attachment, and {@code long}
     * addition overflow <em>before</em> mutating any links so a rejected append leaves both the
     * queue and node unchanged.
     */
    void append(OrderNode node) {
        Objects.requireNonNull(node, "node must not be null");
        if (node.priceMicros() != priceMicros) {
            throw new IllegalArgumentException(
                    "Order price " + node.priceMicros() + " does not match queue price " + priceMicros);
        }
        long remaining = node.remainingQuantity();
        if (remaining <= 0) {
            throw new IllegalArgumentException("OrderNode remainingQuantity must be > 0, got " + remaining);
        }
        if (node.isAttached()) {
            throw new IllegalStateException("OrderNode " + node.orderId() + " is already attached to a queue");
        }

        // Compute new total and size before attaching links so ArithmeticException leaves state untouched.
        long updatedTotal = Math.addExact(totalQuantity, remaining);
        int updatedSize = Math.incrementExact(size);
        OrderNode oldTail = tail;
        node.attachAtTail(this, oldTail);
        if (oldTail == null) {
            head = node;
        } else {
            oldTail.setNext(node);
        }
        tail = node;
        size = updatedSize;
        totalQuantity = updatedTotal;
    }

    /**
     * Unlinks an arbitrary resting order node from this queue in {@code O(1)} time.
     *
     * @throws IllegalStateException if {@code node} is detached or belongs to a different queue
     */
    void remove(OrderNode node) {
        Objects.requireNonNull(node, "node must not be null");
        if (node.ownerQueue() != this) {
            throw new IllegalStateException("OrderNode " + node.orderId() + " does not belong to this queue");
        }

        OrderNode prevNode = node.prev();
        OrderNode nextNode = node.next();
        if (prevNode == null) {
            head = nextNode;
        } else {
            prevNode.setNext(nextNode);
        }
        if (nextNode == null) {
            tail = prevNode;
        } else {
            nextNode.setPrev(prevNode);
        }

        node.detach();
        size--;
        totalQuantity = Math.subtractExact(totalQuantity, node.remainingQuantity());
    }

    /**
     * Applies a fill of {@code fillQuantity} to the FIFO head order, automatically unlinking and
     * clearing {@code head} when its {@code remainingQuantity} reaches {@code 0}.
     *
     * @return the head {@link OrderNode} that was partially or completely filled
     * @throws IllegalStateException if the queue is empty
     * @throws IllegalArgumentException if {@code fillQuantity <= 0} or exceeds head remaining quantity
     */
    OrderNode decrementHead(long fillQuantity) {
        OrderNode currentHead = head;
        if (currentHead == null) {
            throw new IllegalStateException("Cannot decrement an empty PriceLevelQueue");
        }

        currentHead.decrementRemaining(fillQuantity);
        totalQuantity = Math.subtractExact(totalQuantity, fillQuantity);

        if (currentHead.remainingQuantity() == 0) {
            OrderNode nextHead = currentHead.next();
            head = nextHead;
            if (nextHead == null) {
                tail = null;
            } else {
                nextHead.setPrev(null);
            }
            currentHead.detach();
            size--;
        }
        return currentHead;
    }
}
