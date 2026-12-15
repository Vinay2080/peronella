package db.peronella.matching.domain;

import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * FIFO waiting line for all resting orders at one exact price (for example, all sellers at $70).
 *
 * <p>Runs append, remove, peekHead, and decrementHead in O(1) time while keeping totalQuantity
 * exact with Math.addExact and Math.subtractExact.
 *
 * <p>Not thread-safe on its own: each market runs sequentially on one dedicated writer thread.
 */
public final class PriceLevelQueue {

    private final long priceMicros;
    private @Nullable OrderNode head;
    private @Nullable OrderNode tail;
    private int size;
    private long totalQuantity;

    /**
     * Creates an empty waiting line for one positive price.
     *
     * @param priceMicros exact limit price shared by every order in this line (must be > 0)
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
     * Adds a detached order to the back (tail) of this line in O(1) time.
     *
     * <p>Checks price match, quantity > 0, non-attachment, and overflow before changing any links, so
     * a failed call leaves both queue and node untouched.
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
     * Removes an order from anywhere in this line (front, middle, or back) in O(1) time.
     *
     * @throws IllegalStateException if the order is already detached or belongs to a different line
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
     * Subtracts a trade fill (e.g. 5 -> 2) from the front (head) order.
     *
     * <p>Automatically removes head from the line when remainingQuantity reaches 0.
     *
     * @return the front OrderNode that was partially or completely filled
     * @throws IllegalStateException if the line is empty
     * @throws IllegalArgumentException if fillQuantity <= 0 or > head's remainingQuantity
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
