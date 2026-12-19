package db.peronella.matching.domain;

import db.peronella.contracts.event.DomainEvent;
import db.peronella.contracts.event.OrderBookDeltaV1;
import db.peronella.contracts.event.OrderSide;
import db.peronella.contracts.event.TradeExecutedV1;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * In-memory price-time priority Limit Order Book for a single electricity market symbol.
 *
 * <p>Uses descending bids and ascending asks {@link TreeMap}s for O(log P) best-price lookup,
 * paired with intrusive FIFO {@link PriceLevelQueue}s and a {@link HashMap} order index for O(1)
 * cancellations. Not thread-safe: a dedicated single-writer executor serializes all calls per
 * market.
 */
public final class LimitOrderBook {

    private final String marketSymbol;
    private final NavigableMap<Long, PriceLevelQueue> bids = new TreeMap<>(Comparator.reverseOrder());
    private final NavigableMap<Long, PriceLevelQueue> asks = new TreeMap<>();
    private final Map<UUID, OrderNode> orderIndex = new HashMap<>();

    private long lastMarketSeq;
    private long nextTradeSequence = 1L;
    private long nextDeltaSequence = 1L;

    /**
     * Creates an empty order book for one tradable market symbol.
     *
     * @param marketSymbol canonical contract symbol (for example, {@code PWR-BASE-ERCOT-1H})
     */
    public LimitOrderBook(String marketSymbol) {
        Objects.requireNonNull(marketSymbol, "marketSymbol must not be null");
        if (marketSymbol.isBlank()) {
            throw new IllegalArgumentException("marketSymbol must not be blank");
        }
        this.marketSymbol = marketSymbol;
    }

    public String marketSymbol() {
        return marketSymbol;
    }

    public long nextTradeSequence() {
        return nextTradeSequence;
    }

    public long nextDeltaSequence() {
        return nextDeltaSequence;
    }

    public @Nullable Long bestBidPriceMicros() {
        return bids.isEmpty() ? null : bids.firstKey();
    }

    public @Nullable Long bestAskPriceMicros() {
        return asks.isEmpty() ? null : asks.firstKey();
    }

    public boolean containsOrder(UUID orderId) {
        Objects.requireNonNull(orderId, "orderId must not be null");
        return orderIndex.containsKey(orderId);
    }

    public int openOrderCount() {
        return orderIndex.size();
    }

    /**
     * Processes one deterministic place or cancel command against the book.
     *
     * @param command PlaceOrder or CancelOrder carrying a strictly increasing {@code marketSeq}
     * @return immutable outcome with fills, generated events, and any evicted BID holdIds
     */
    public MatchOutcome process(MatchCommand command) {
        Objects.requireNonNull(command, "command must not be null");
        if (command.marketSeq() <= lastMarketSeq) {
            throw new IllegalArgumentException("marketSeq must be > " + lastMarketSeq + ", got " + command.marketSeq());
        }
        return switch (command) {
            case MatchCommand.PlaceOrder place -> placeOrder(place);
            case MatchCommand.CancelOrder cancel -> cancelOrder(cancel);
        };
    }

    /** Captures an immutable deep snapshot of book depth, FIFO queues, and sequence counters. */
    public BookSnapshot snapshot() {
        return new BookSnapshot(
                marketSymbol, nextTradeSequence, nextDeltaSequence, snapshotSide(bids), snapshotSide(asks));
    }

    private MatchOutcome placeOrder(MatchCommand.PlaceOrder cmd) {
        if (orderIndex.containsKey(cmd.orderId())) {
            throw new IllegalArgumentException("Duplicate resting orderId: " + cmd.orderId());
        }

        OrderSide opposingSide = cmd.side() == OrderSide.BID ? OrderSide.ASK : OrderSide.BID;
        NavigableMap<Long, PriceLevelQueue> opposingBook = sideBook(opposingSide);
        List<DomainEvent> events = new ArrayList<>();
        List<UUID> releasedHoldIds = new ArrayList<>();

        MatchLoopState state = sweepOpposingBook(cmd, opposingSide, opposingBook, events, releasedHoldIds);
        MatchOutcome outcome = finalizeOrderPlacement(cmd, state, events, releasedHoldIds);
        lastMarketSeq = cmd.marketSeq();
        return outcome;
    }

    private MatchLoopState sweepOpposingBook(
            MatchCommand.PlaceOrder cmd,
            OrderSide opposingSide,
            NavigableMap<Long, PriceLevelQueue> opposingBook,
            List<DomainEvent> events,
            List<UUID> releasedHoldIds) {
        long remaining = cmd.quantity();
        long filled = 0L;
        boolean haltedByStp = false;

        while (remaining > 0 && !opposingBook.isEmpty()) {
            Map.Entry<Long, PriceLevelQueue> bestEntry = opposingBook.firstEntry();
            long levelPrice = bestEntry.getKey();
            if (cmd.orderType() == OrderType.LIMIT && !pricesCross(cmd.side(), cmd.priceMicros(), levelPrice)) {
                break;
            }
            PriceLevelQueue queue = bestEntry.getValue();
            LevelSweepResult levelResult = sweepPriceLevel(cmd, queue, remaining, filled, events, releasedHoldIds);
            remaining = levelResult.remaining();
            filled = levelResult.filled();
            haltedByStp = levelResult.haltedByStp();

            if (queue.isEmpty()) {
                opposingBook.remove(levelPrice);
            }
            if (levelResult.levelMutated()) {
                events.add(buildDeltaEvent(opposingSide, levelPrice, queue.totalQuantity(), cmd.occurredAt()));
            }
            if (haltedByStp) {
                break;
            }
        }
        return new MatchLoopState(filled, remaining, haltedByStp);
    }

    private LevelSweepResult sweepPriceLevel(
            MatchCommand.PlaceOrder cmd,
            PriceLevelQueue queue,
            long initialRemaining,
            long initialFilled,
            List<DomainEvent> events,
            List<UUID> releasedHoldIds) {
        long remaining = initialRemaining;
        long filled = initialFilled;
        boolean levelMutated = false;
        boolean haltedByStp = false;

        while (remaining > 0 && !queue.isEmpty()) {
            OrderNode maker = Objects.requireNonNull(queue.peekHead());
            if (cmd.accountId().equals(maker.accountId())) {
                if (cmd.stpMode() != StpMode.CANCEL_TAKER) {
                    evictMaker(queue, maker, releasedHoldIds);
                    levelMutated = true;
                }
                if (cmd.stpMode() != StpMode.CANCEL_MAKER) {
                    haltedByStp = true;
                    break;
                }
                continue;
            }

            long fillQty = Math.min(remaining, maker.remainingQuantity());
            UUID buyerHoldId = cmd.side() == OrderSide.BID
                    ? Objects.requireNonNull(cmd.holdId())
                    : Objects.requireNonNull(maker.holdId());
            events.add(buildTradeEvent(cmd, maker, fillQty, buyerHoldId));
            queue.decrementHead(fillQty);
            if (!maker.isAttached()) {
                orderIndex.remove(maker.orderId());
            }
            remaining = Math.subtractExact(remaining, fillQty);
            filled = Math.addExact(filled, fillQty);
            levelMutated = true;
        }
        return new LevelSweepResult(filled, remaining, levelMutated, haltedByStp);
    }

    private MatchOutcome finalizeOrderPlacement(
            MatchCommand.PlaceOrder cmd, MatchLoopState state, List<DomainEvent> events, List<UUID> releasedHoldIds) {
        if (state.remaining() == 0) {
            return new MatchOutcome(true, OrderStatus.FILLED, state.filled(), 0L, events, releasedHoldIds);
        }
        if (state.haltedByStp()) {
            OrderStatus status = state.filled() > 0 ? OrderStatus.PARTIALLY_FILLED : OrderStatus.REJECTED_STP;
            return new MatchOutcome(true, status, state.filled(), state.remaining(), events, releasedHoldIds);
        }
        if (cmd.orderType() == OrderType.MARKET) {
            OrderStatus status = state.filled() > 0 ? OrderStatus.PARTIALLY_FILLED : OrderStatus.REJECTED_NO_LIQUIDITY;
            return new MatchOutcome(true, status, state.filled(), state.remaining(), events, releasedHoldIds);
        }

        OrderNode resting = new OrderNode(
                cmd.orderId(), cmd.accountId(), cmd.holdId(), cmd.side(), cmd.priceMicros(), cmd.quantity());
        if (state.filled() > 0) {
            resting.decrementRemaining(state.filled());
        }
        PriceLevelQueue ownQueue = sideBook(cmd.side()).computeIfAbsent(cmd.priceMicros(), PriceLevelQueue::new);
        ownQueue.append(resting);
        orderIndex.put(resting.orderId(), resting);
        events.add(buildDeltaEvent(cmd.side(), cmd.priceMicros(), ownQueue.totalQuantity(), cmd.occurredAt()));

        OrderStatus status = state.filled() > 0 ? OrderStatus.PARTIALLY_FILLED : OrderStatus.ACCEPTED;
        return new MatchOutcome(true, status, state.filled(), state.remaining(), events, releasedHoldIds);
    }

    private MatchOutcome cancelOrder(MatchCommand.CancelOrder cmd) {
        OrderNode node = orderIndex.get(cmd.orderId());
        if (node == null) {
            return MatchOutcome.notApplied();
        }
        lastMarketSeq = cmd.marketSeq();

        NavigableMap<Long, PriceLevelQueue> sideBook = sideBook(node.side());
        PriceLevelQueue queue = Objects.requireNonNull(
                sideBook.get(node.priceMicros()), "Missing PriceLevelQueue for attached OrderNode");
        queue.remove(node);
        orderIndex.remove(node.orderId());
        if (queue.isEmpty()) {
            sideBook.remove(node.priceMicros());
        }

        OrderBookDeltaV1 delta =
                buildDeltaEvent(node.side(), node.priceMicros(), queue.totalQuantity(), cmd.occurredAt());
        List<UUID> released = node.holdId() != null ? List.of(node.holdId()) : List.of();
        long filledQty = Math.subtractExact(node.originalQuantity(), node.remainingQuantity());
        return new MatchOutcome(
                true, OrderStatus.CANCELED, filledQty, node.remainingQuantity(), List.of(delta), released);
    }

    private void evictMaker(PriceLevelQueue queue, OrderNode maker, List<UUID> releasedHoldIds) {
        queue.remove(maker);
        orderIndex.remove(maker.orderId());
        if (maker.holdId() != null) {
            releasedHoldIds.add(maker.holdId());
        }
    }

    private NavigableMap<Long, PriceLevelQueue> sideBook(OrderSide side) {
        return side == OrderSide.BID ? bids : asks;
    }

    private static boolean pricesCross(OrderSide incomingSide, long incomingPrice, long restingPrice) {
        return incomingSide == OrderSide.BID ? incomingPrice >= restingPrice : incomingPrice <= restingPrice;
    }

    private TradeExecutedV1 buildTradeEvent(
            MatchCommand.PlaceOrder taker, OrderNode maker, long fillQty, UUID buyerHoldId) {
        long tradeSeq = nextTradeSequence++;
        long tradePrice = maker.priceMicros();
        long notional = Math.multiplyExact(tradePrice, fillQty);
        return new TradeExecutedV1(
                deterministicUuid("trade-event:" + marketSymbol + ":" + tradeSeq),
                taker.occurredAt(),
                deterministicUuid("trade:" + marketSymbol + ":" + tradeSeq),
                marketSymbol,
                tradeSeq,
                maker.orderId(),
                taker.orderId(),
                maker.accountId(),
                taker.accountId(),
                taker.side(),
                buyerHoldId,
                tradePrice,
                fillQty,
                notional);
    }

    private OrderBookDeltaV1 buildDeltaEvent(
            OrderSide side, long priceMicros, long newTotalQuantity, Instant occurredAt) {
        long deltaSeq = nextDeltaSequence++;
        return new OrderBookDeltaV1(
                deterministicUuid("delta-event:" + marketSymbol + ":" + deltaSeq),
                occurredAt,
                marketSymbol,
                deltaSeq,
                side,
                priceMicros,
                newTotalQuantity);
    }

    private static UUID deterministicUuid(String key) {
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    }

    private static List<PriceLevelSnapshot> snapshotSide(NavigableMap<Long, PriceLevelQueue> sideBook) {
        List<PriceLevelSnapshot> levels = new ArrayList<>(sideBook.size());
        for (PriceLevelQueue queue : sideBook.values()) {
            List<OrderSnapshot> orders = new ArrayList<>(queue.size());
            for (OrderNode node = queue.peekHead(); node != null; node = node.next()) {
                orders.add(new OrderSnapshot(
                        node.orderId(),
                        node.accountId(),
                        node.holdId(),
                        node.side(),
                        node.priceMicros(),
                        node.originalQuantity(),
                        node.remainingQuantity()));
            }
            levels.add(new PriceLevelSnapshot(queue.priceMicros(), queue.totalQuantity(), orders));
        }
        return levels;
    }

    private record MatchLoopState(long filled, long remaining, boolean haltedByStp) {}

    private record LevelSweepResult(long filled, long remaining, boolean levelMutated, boolean haltedByStp) {}

    /** Immutable point-in-time snapshot of the full book for deterministic WAL replay checks. */
    public record BookSnapshot(
            String marketSymbol,
            long nextTradeSequence,
            long nextDeltaSequence,
            List<PriceLevelSnapshot> bids,
            List<PriceLevelSnapshot> asks) {

        public BookSnapshot {
            Objects.requireNonNull(marketSymbol, "marketSymbol must not be null");
            bids = List.copyOf(Objects.requireNonNull(bids, "bids must not be null"));
            asks = List.copyOf(Objects.requireNonNull(asks, "asks must not be null"));
        }
    }

    /** Immutable snapshot of one price level in FIFO head-to-tail order. */
    public record PriceLevelSnapshot(long priceMicros, long totalQuantity, List<OrderSnapshot> orders) {

        public PriceLevelSnapshot {
            orders = List.copyOf(Objects.requireNonNull(orders, "orders must not be null"));
        }
    }

    /** Immutable snapshot of one resting order inside a price level. */
    public record OrderSnapshot(
            UUID orderId,
            UUID accountId,
            @Nullable UUID holdId,
            OrderSide side,
            long priceMicros,
            long originalQuantity,
            long remainingQuantity) {}
}
