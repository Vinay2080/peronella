package db.peronella.matching.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import db.peronella.contracts.event.OrderSide;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PriceLevelQueueTest {

    private static final long PRICE_MICROS = 2_500_000L;

    @Test
    void enumsExposeExpectedDomainValues() {
        assertThat(OrderType.values()).containsExactly(OrderType.LIMIT, OrderType.MARKET);
        assertThat(StpMode.values()).containsExactly(StpMode.CANCEL_TAKER, StpMode.CANCEL_MAKER, StpMode.CANCEL_BOTH);
        assertThat(OrderStatus.values())
                .containsExactly(
                        OrderStatus.ACCEPTED,
                        OrderStatus.PARTIALLY_FILLED,
                        OrderStatus.FILLED,
                        OrderStatus.CANCELED,
                        OrderStatus.REJECTED_STP,
                        OrderStatus.REJECTED_NO_LIQUIDITY,
                        OrderStatus.REJECTED_MARKET_HALTED);
    }

    @Test
    void orderNodeValidatesArgumentsAndSupportsNullableHoldIdForAsks() {
        UUID orderId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        UUID holdId = UUID.randomUUID();

        OrderNode bid = new OrderNode(orderId, accountId, holdId, OrderSide.BID, PRICE_MICROS, 10L);
        OrderNode ask = new OrderNode(UUID.randomUUID(), accountId, null, OrderSide.ASK, PRICE_MICROS, 5L);

        assertThat(bid.orderId()).isEqualTo(orderId);
        assertThat(bid.accountId()).isEqualTo(accountId);
        assertThat(bid.holdId()).isEqualTo(holdId);
        assertThat(bid.side()).isEqualTo(OrderSide.BID);
        assertThat(bid.priceMicros()).isEqualTo(PRICE_MICROS);
        assertThat(bid.originalQuantity()).isEqualTo(10L);
        assertThat(bid.remainingQuantity()).isEqualTo(10L);
        assertThat(bid.isAttached()).isFalse();

        assertThat(ask.holdId()).isNull();
        assertThat(ask.remainingQuantity()).isEqualTo(5L);

        assertThatThrownBy(() -> new OrderNode(orderId, accountId, holdId, OrderSide.BID, 0L, 10L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrderNode(orderId, accountId, holdId, OrderSide.BID, PRICE_MICROS, 0L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrderNode(orderId, accountId, null, OrderSide.BID, PRICE_MICROS, 10L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrderNode(orderId, accountId, holdId, OrderSide.ASK, PRICE_MICROS, 10L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrderNode(orderId, accountId, holdId, OrderSide.BID, Long.MAX_VALUE / 2, 4L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void queueRejectsNonPositivePrice() {
        assertThatThrownBy(() -> new PriceLevelQueue(0L)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PriceLevelQueue(-100L)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void appendMaintainsFifoOrderSizeAndTotalQuantity() {
        PriceLevelQueue queue = new PriceLevelQueue(PRICE_MICROS);
        assertThat(queue.isEmpty()).isTrue();
        assertThat(queue.size()).isZero();
        assertThat(queue.totalQuantity()).isZero();
        assertThat(queue.peekHead()).isNull();

        OrderNode first = bidNode(3L);
        OrderNode second = bidNode(7L);
        OrderNode third = bidNode(5L);

        queue.append(first);
        queue.append(second);
        queue.append(third);

        assertThat(queue.priceMicros()).isEqualTo(PRICE_MICROS);
        assertThat(queue.isEmpty()).isFalse();
        assertThat(queue.size()).isEqualTo(3);
        assertThat(queue.totalQuantity()).isEqualTo(15L);
        assertThat(queue.peekHead()).isSameAs(first);
        assertThat(first.isAttached()).isTrue();
        assertThat(second.isAttached()).isTrue();
        assertThat(third.isAttached()).isTrue();
    }

    @Test
    void removeOnlyNodeClearsHeadTailAndTotals() {
        PriceLevelQueue queue = new PriceLevelQueue(PRICE_MICROS);
        OrderNode only = bidNode(12L);

        queue.append(only);
        queue.remove(only);

        assertThat(queue.isEmpty()).isTrue();
        assertThat(queue.size()).isZero();
        assertThat(queue.totalQuantity()).isZero();
        assertThat(queue.peekHead()).isNull();
        assertThat(only.isAttached()).isFalse();
    }

    @Test
    void removeHeadMiddleAndTailMaintainsPointerConsistency() {
        PriceLevelQueue queue = new PriceLevelQueue(PRICE_MICROS);
        OrderNode a = bidNode(2L);
        OrderNode b = bidNode(4L);
        OrderNode c = bidNode(6L);
        OrderNode d = bidNode(8L);

        queue.append(a);
        queue.append(b);
        queue.append(c);
        queue.append(d);

        // Remove middle (b): order becomes a -> c -> d (2 + 6 + 8 = 16)
        queue.remove(b);
        assertThat(b.isAttached()).isFalse();
        assertThat(queue.size()).isEqualTo(3);
        assertThat(queue.totalQuantity()).isEqualTo(16L);
        assertThat(queue.peekHead()).isSameAs(a);

        // Remove head (a): order becomes c -> d (6 + 8 = 14)
        queue.remove(a);
        assertThat(a.isAttached()).isFalse();
        assertThat(queue.size()).isEqualTo(2);
        assertThat(queue.totalQuantity()).isEqualTo(14L);
        assertThat(queue.peekHead()).isSameAs(c);

        // Remove tail (d): order becomes c
        queue.remove(d);
        assertThat(d.isAttached()).isFalse();
        assertThat(queue.size()).isEqualTo(1);
        assertThat(queue.totalQuantity()).isEqualTo(6L);
        assertThat(queue.peekHead()).isSameAs(c);

        // Append after tail removal still works cleanly
        OrderNode e = bidNode(9L);
        queue.append(e);
        assertThat(queue.size()).isEqualTo(2);
        assertThat(queue.totalQuantity()).isEqualTo(15L);
        assertThat(queue.peekHead()).isSameAs(c);

        queue.remove(c);
        assertThat(queue.peekHead()).isSameAs(e);
        queue.remove(e);
        assertThat(queue.isEmpty()).isTrue();
    }

    @Test
    void invalidAppendAndRemoveTransitionsFailFast() {
        PriceLevelQueue queueA = new PriceLevelQueue(PRICE_MICROS);
        PriceLevelQueue queueB = new PriceLevelQueue(PRICE_MICROS);
        PriceLevelQueue wrongPriceQueue = new PriceLevelQueue(PRICE_MICROS + 1L);

        OrderNode node = bidNode(10L);
        queueA.append(node);

        // Appending an already-attached node to same or another queue must fail
        assertThatThrownBy(() -> queueA.append(node)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> queueB.append(node)).isInstanceOf(IllegalStateException.class);

        // Removing from wrong queue must fail without mutating either queue
        assertThatThrownBy(() -> queueB.remove(node)).isInstanceOf(IllegalStateException.class);
        assertThat(queueA.size()).isEqualTo(1);
        assertThat(queueA.totalQuantity()).isEqualTo(10L);
        assertThat(queueB.isEmpty()).isTrue();

        // Removing twice must fail
        queueA.remove(node);
        assertThatThrownBy(() -> queueA.remove(node)).isInstanceOf(IllegalStateException.class);

        // Wrong price level must fail
        assertThatThrownBy(() -> wrongPriceQueue.append(node)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void decrementHeadSupportsPartialAndFullAutoEviction() {
        PriceLevelQueue queue = new PriceLevelQueue(PRICE_MICROS);
        OrderNode first = bidNode(10L);
        OrderNode second = bidNode(5L);
        queue.append(first);
        queue.append(second);

        // Partial fill keeps first at head
        OrderNode afterPartial = queue.decrementHead(4L);
        assertThat(afterPartial).isSameAs(first);
        assertThat(first.remainingQuantity()).isEqualTo(6L);
        assertThat(first.originalQuantity()).isEqualTo(10L);
        assertThat(first.isAttached()).isTrue();
        assertThat(queue.peekHead()).isSameAs(first);
        assertThat(queue.size()).isEqualTo(2);
        assertThat(queue.totalQuantity()).isEqualTo(11L);

        // Invalid decrement bounds throw
        assertThatThrownBy(() -> queue.decrementHead(0L)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> queue.decrementHead(-2L)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> queue.decrementHead(7L)).isInstanceOf(IllegalArgumentException.class);

        // Exact fill auto-evicts first and advances head to second
        OrderNode evictedFirst = queue.decrementHead(6L);
        assertThat(evictedFirst).isSameAs(first);
        assertThat(first.remainingQuantity()).isZero();
        assertThat(first.isAttached()).isFalse();
        assertThat(queue.peekHead()).isSameAs(second);
        assertThat(queue.size()).isEqualTo(1);
        assertThat(queue.totalQuantity()).isEqualTo(5L);

        // Already-evicted head cannot be removed or re-appended with 0 remaining quantity
        assertThatThrownBy(() -> queue.remove(first)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> queue.append(first)).isInstanceOf(IllegalArgumentException.class);

        // Evict final node
        queue.decrementHead(5L);
        assertThat(queue.isEmpty()).isTrue();
        assertThat(queue.peekHead()).isNull();
        assertThat(queue.totalQuantity()).isZero();

        // Decrementing empty queue throws
        assertThatThrownBy(() -> queue.decrementHead(1L)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void appendThrowsArithmeticExceptionOnTotalQuantityOverflow() {
        PriceLevelQueue queue = new PriceLevelQueue(1L);
        OrderNode existing = new OrderNode(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), OrderSide.BID, 1L, Long.MAX_VALUE - 5L);
        queue.append(existing);

        OrderNode overflowNode =
                new OrderNode(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), OrderSide.BID, 1L, 10L);
        assertThatThrownBy(() -> queue.append(overflowNode)).isInstanceOf(ArithmeticException.class);
        assertThat(overflowNode.isAttached()).isFalse();
        assertThat(queue.size()).isEqualTo(1);
        assertThat(queue.totalQuantity()).isEqualTo(Long.MAX_VALUE - 5L);
    }

    @Test
    void cancelAfterPartialFillAdjustsTotalQuantityByRemainingNotOriginal() {
        PriceLevelQueue queue = new PriceLevelQueue(PRICE_MICROS);
        OrderNode first = bidNode(10L);
        OrderNode second = bidNode(6L);
        queue.append(first);
        queue.append(second);

        queue.decrementHead(4L);
        assertThat(first.remainingQuantity()).isEqualTo(6L);
        assertThat(queue.totalQuantity()).isEqualTo(12L);

        queue.remove(first);
        assertThat(first.isAttached()).isFalse();
        assertThat(first.remainingQuantity()).isEqualTo(6L);
        assertThat(queue.size()).isEqualTo(1);
        assertThat(queue.totalQuantity()).isEqualTo(6L);
        assertThat(queue.peekHead()).isSameAs(second);

        queue.remove(second);
        assertThat(queue.isEmpty()).isTrue();
        assertThat(queue.totalQuantity()).isZero();
        assertThat(queue.peekHead()).isNull();
    }

    @Test
    @SuppressWarnings("DataFlowIssue")
    void nullArgumentsFailFastWithNullPointerException() {
        PriceLevelQueue queue = new PriceLevelQueue(PRICE_MICROS);
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> new OrderNode(null, id, null, OrderSide.ASK, PRICE_MICROS, 1L))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new OrderNode(id, null, null, OrderSide.ASK, PRICE_MICROS, 1L))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new OrderNode(id, id, null, null, PRICE_MICROS, 1L))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> queue.append(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> queue.remove(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void randomizedAppendRemoveAndDecrementMatchReferenceFifoModel() {
        PriceLevelQueue queue = new PriceLevelQueue(PRICE_MICROS);
        List<OrderNode> model = new ArrayList<>();
        Random random = new Random(42L);

        for (int step = 0; step < 300; step++) {
            int action = model.isEmpty() ? 0 : random.nextInt(3);
            switch (action) {
                case 0 -> {
                    long qty = 1L + random.nextInt(25);
                    OrderNode node = bidNode(qty);
                    queue.append(node);
                    model.add(node);
                }
                case 1 -> {
                    int idx = random.nextInt(model.size());
                    OrderNode removed = model.remove(idx);
                    queue.remove(removed);
                    assertThat(removed.isAttached()).isFalse();
                }
                default -> {
                    OrderNode head = model.getFirst();
                    long fill = 1L + random.nextLong(head.remainingQuantity());
                    OrderNode affected = queue.decrementHead(fill);
                    assertThat(affected).isSameAs(head);
                    if (head.remainingQuantity() == 0L) {
                        model.removeFirst();
                        assertThat(head.isAttached()).isFalse();
                    } else {
                        assertThat(head.isAttached()).isTrue();
                    }
                }
            }

            long expectedTotal =
                    model.stream().mapToLong(OrderNode::remainingQuantity).sum();
            assertThat(queue.isEmpty()).isEqualTo(model.isEmpty());
            assertThat(queue.size()).isEqualTo(model.size());
            assertThat(queue.totalQuantity()).isEqualTo(expectedTotal);
            assertThat(queue.peekHead()).isSameAs(model.isEmpty() ? null : model.getFirst());
        }
    }

    private static OrderNode bidNode(long quantity) {
        return new OrderNode(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), OrderSide.BID, PRICE_MICROS, quantity);
    }
}
