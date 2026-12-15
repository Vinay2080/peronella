package db.peronella.matching.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import db.peronella.contracts.event.OrderBookDeltaV1;
import db.peronella.contracts.event.OrderSide;
import db.peronella.contracts.event.TradeExecutedV1;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LimitOrderBookTest {

    private static final String MARKET = "H100-80G-US-EAST-1HR";
    private static final Instant T0 = Instant.parse("2026-12-16T00:00:00Z");

    @Test
    void commandsValidateInvariants() {
        UUID orderId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        UUID holdId = UUID.randomUUID();

        assertThatThrownBy(() -> new MatchCommand.PlaceOrder(
                        orderId,
                        accountId,
                        null,
                        OrderSide.BID,
                        OrderType.LIMIT,
                        StpMode.CANCEL_TAKER,
                        100L,
                        1L,
                        1L,
                        T0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MatchCommand.PlaceOrder(
                        orderId,
                        accountId,
                        holdId,
                        OrderSide.ASK,
                        OrderType.LIMIT,
                        StpMode.CANCEL_TAKER,
                        100L,
                        1L,
                        1L,
                        T0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MatchCommand.PlaceOrder(
                        orderId,
                        accountId,
                        holdId,
                        OrderSide.BID,
                        OrderType.LIMIT,
                        StpMode.CANCEL_TAKER,
                        0L,
                        1L,
                        1L,
                        T0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MatchCommand.PlaceOrder(
                        orderId,
                        accountId,
                        holdId,
                        OrderSide.BID,
                        OrderType.MARKET,
                        StpMode.CANCEL_TAKER,
                        100L,
                        1L,
                        1L,
                        T0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MatchCommand.PlaceOrder(
                        orderId,
                        accountId,
                        holdId,
                        OrderSide.BID,
                        OrderType.LIMIT,
                        StpMode.CANCEL_TAKER,
                        Long.MAX_VALUE / 2,
                        4L,
                        1L,
                        T0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MatchCommand.CancelOrder(orderId, 0L, T0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LimitOrderBook("   ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void restingBidsAndAsksSortByBestPriceAndRejectDuplicatesOrStaleSeq() {
        LimitOrderBook book = new LimitOrderBook(MARKET);
        UUID buyer1 = UUID.randomUUID();
        UUID buyer2 = UUID.randomUUID();
        UUID seller1 = UUID.randomUUID();
        UUID seller2 = UUID.randomUUID();

        UUID bidLowId = UUID.randomUUID();
        MatchOutcome lowBid = book.process(limitBid(bidLowId, buyer1, 100L, 5L, 1L));
        MatchOutcome highBid = book.process(limitBid(UUID.randomUUID(), buyer2, 120L, 3L, 2L));
        MatchOutcome highAsk = book.process(limitAsk(UUID.randomUUID(), seller1, 150L, 4L, 3L));
        MatchOutcome lowAsk = book.process(limitAsk(UUID.randomUUID(), seller2, 140L, 6L, 4L));

        assertThat(lowBid.applied()).isTrue();
        assertThat(lowBid.status()).isEqualTo(OrderStatus.ACCEPTED);
        assertThat(highBid.status()).isEqualTo(OrderStatus.ACCEPTED);
        assertThat(highAsk.status()).isEqualTo(OrderStatus.ACCEPTED);
        assertThat(lowAsk.status()).isEqualTo(OrderStatus.ACCEPTED);

        assertThat(book.bestBidPriceMicros()).isEqualTo(120L);
        assertThat(book.bestAskPriceMicros()).isEqualTo(140L);
        assertThat(book.nextTradeSequence()).isEqualTo(1L);
        assertThat(book.nextDeltaSequence()).isEqualTo(5L);

        assertThatThrownBy(() -> book.process(limitBid(bidLowId, buyer1, 110L, 2L, 5L)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> book.process(limitBid(UUID.randomUUID(), buyer1, 110L, 2L, 4L)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void multiLevelSweepExecutesAtMakerPricesInFifoOrderAndRestsRemainder() {
        LimitOrderBook book = new LimitOrderBook(MARKET);
        UUID sellerA = UUID.randomUUID();
        UUID sellerB = UUID.randomUUID();
        UUID buyer = UUID.randomUUID();

        UUID ask1 = UUID.randomUUID();
        UUID ask2 = UUID.randomUUID();
        UUID ask3 = UUID.randomUUID();
        book.process(limitAsk(ask1, sellerA, 100L, 4L, 1L));
        book.process(limitAsk(ask2, sellerB, 100L, 6L, 2L));
        book.process(limitAsk(ask3, sellerA, 110L, 5L, 3L));

        UUID bidId = UUID.randomUUID();
        UUID bidHold = UUID.randomUUID();
        MatchOutcome outcome = book.process(new MatchCommand.PlaceOrder(
                bidId, buyer, bidHold, OrderSide.BID, OrderType.LIMIT, StpMode.CANCEL_TAKER, 110L, 18L, 4L, T0));

        assertThat(outcome.applied()).isTrue();
        assertThat(outcome.status()).isEqualTo(OrderStatus.PARTIALLY_FILLED);
        assertThat(outcome.filledQuantity()).isEqualTo(15L);
        assertThat(outcome.remainingQuantity()).isEqualTo(3L);
        assertThat(outcome.releasedHoldIds()).isEmpty();

        List<TradeExecutedV1> trades = outcome.events().stream()
                .filter(TradeExecutedV1.class::isInstance)
                .map(TradeExecutedV1.class::cast)
                .toList();
        assertThat(trades).hasSize(3);
        assertThat(trades.getFirst()).satisfies(t -> {
            assertThat(t.sequenceNumber()).isEqualTo(1L);
            assertThat(t.makerOrderId()).isEqualTo(ask1);
            assertThat(t.takerOrderId()).isEqualTo(bidId);
            assertThat(t.takerSide()).isEqualTo(OrderSide.BID);
            assertThat(t.holdId()).isEqualTo(bidHold);
            assertThat(t.priceMicros()).isEqualTo(100L);
            assertThat(t.quantity()).isEqualTo(4L);
            assertThat(t.totalNotionalMicros()).isEqualTo(400L);
            assertThat(t.tradeId())
                    .isEqualTo(UUID.nameUUIDFromBytes(("trade:" + MARKET + ":1").getBytes(StandardCharsets.UTF_8)));
            assertThat(t.eventId())
                    .isEqualTo(
                            UUID.nameUUIDFromBytes(("trade-event:" + MARKET + ":1").getBytes(StandardCharsets.UTF_8)));
        });
        assertThat(trades.get(1).makerOrderId()).isEqualTo(ask2);
        assertThat(trades.get(1).sequenceNumber()).isEqualTo(2L);
        assertThat(trades.get(2).makerOrderId()).isEqualTo(ask3);
        assertThat(trades.get(2).priceMicros()).isEqualTo(110L);
        assertThat(trades.get(2).sequenceNumber()).isEqualTo(3L);

        List<OrderBookDeltaV1> deltas = outcome.events().stream()
                .filter(OrderBookDeltaV1.class::isInstance)
                .map(OrderBookDeltaV1.class::cast)
                .toList();
        assertThat(deltas).hasSize(3);
        assertThat(deltas.getFirst().side()).isEqualTo(OrderSide.ASK);
        assertThat(deltas.getFirst().priceMicros()).isEqualTo(100L);
        assertThat(deltas.getFirst().newTotalQuantityAtLevel()).isZero();
        assertThat(deltas.getFirst().sequenceNumber()).isEqualTo(4L);
        assertThat(deltas.get(1).side()).isEqualTo(OrderSide.ASK);
        assertThat(deltas.get(1).priceMicros()).isEqualTo(110L);
        assertThat(deltas.get(1).newTotalQuantityAtLevel()).isZero();
        assertThat(deltas.get(1).sequenceNumber()).isEqualTo(5L);
        assertThat(deltas.get(2).side()).isEqualTo(OrderSide.BID);
        assertThat(deltas.get(2).priceMicros()).isEqualTo(110L);
        assertThat(deltas.get(2).newTotalQuantityAtLevel()).isEqualTo(3L);
        assertThat(deltas.get(2).sequenceNumber()).isEqualTo(6L);

        assertThat(book.bestAskPriceMicros()).isNull();
        assertThat(book.bestBidPriceMicros()).isEqualTo(110L);
        assertThat(book.containsOrder(bidId)).isTrue();
        assertThat(book.nextTradeSequence()).isEqualTo(4L);
        assertThat(book.nextDeltaSequence()).isEqualTo(7L);
    }

    @Test
    void marketOrdersHandleEmptyBookPartialFillsAndSellerTakerHoldId() {
        LimitOrderBook book = new LimitOrderBook(MARKET);
        UUID buyer = UUID.randomUUID();
        UUID seller = UUID.randomUUID();
        UUID buyerHold = UUID.randomUUID();
        UUID sellerHold = UUID.randomUUID();

        MatchOutcome emptyMarket = book.process(new MatchCommand.PlaceOrder(
                UUID.randomUUID(),
                buyer,
                buyerHold,
                OrderSide.BID,
                OrderType.MARKET,
                StpMode.CANCEL_TAKER,
                0L,
                5L,
                1L,
                T0));
        assertThat(emptyMarket.applied()).isTrue();
        assertThat(emptyMarket.status()).isEqualTo(OrderStatus.REJECTED_NO_LIQUIDITY);
        assertThat(emptyMarket.filledQuantity()).isZero();
        assertThat(emptyMarket.remainingQuantity()).isEqualTo(5L);
        assertThat(emptyMarket.events()).isEmpty();
        assertThat(book.openOrderCount()).isZero();

        UUID restingBidId = UUID.randomUUID();
        book.process(new MatchCommand.PlaceOrder(
                restingBidId,
                buyer,
                buyerHold,
                OrderSide.BID,
                OrderType.LIMIT,
                StpMode.CANCEL_TAKER,
                200L,
                4L,
                2L,
                T0));

        UUID marketAskId = UUID.randomUUID();
        MatchOutcome partialMarketAsk = book.process(new MatchCommand.PlaceOrder(
                marketAskId, seller, null, OrderSide.ASK, OrderType.MARKET, StpMode.CANCEL_TAKER, 0L, 10L, 3L, T0));

        assertThat(partialMarketAsk.status()).isEqualTo(OrderStatus.PARTIALLY_FILLED);
        assertThat(partialMarketAsk.filledQuantity()).isEqualTo(4L);
        assertThat(partialMarketAsk.remainingQuantity()).isEqualTo(6L);
        assertThat(book.containsOrder(marketAskId)).isFalse();
        assertThat(book.bestBidPriceMicros()).isNull();

        TradeExecutedV1 trade = partialMarketAsk.events().stream()
                .filter(TradeExecutedV1.class::isInstance)
                .map(TradeExecutedV1.class::cast)
                .findFirst()
                .orElseThrow();
        assertThat(trade.takerSide()).isEqualTo(OrderSide.ASK);
        assertThat(trade.holdId()).isEqualTo(buyerHold);

        book.process(new MatchCommand.PlaceOrder(
                UUID.randomUUID(),
                buyer,
                sellerHold,
                OrderSide.BID,
                OrderType.LIMIT,
                StpMode.CANCEL_TAKER,
                210L,
                5L,
                4L,
                T0));
        MatchOutcome fullMarketAsk = book.process(new MatchCommand.PlaceOrder(
                UUID.randomUUID(),
                seller,
                null,
                OrderSide.ASK,
                OrderType.MARKET,
                StpMode.CANCEL_TAKER,
                0L,
                5L,
                5L,
                T0));
        assertThat(fullMarketAsk.status()).isEqualTo(OrderStatus.FILLED);
        assertThat(fullMarketAsk.remainingQuantity()).isZero();
    }

    @Test
    void cancelOrderUpdatesLevelsReleasesHoldIdAndHandlesMissingOrders() {
        LimitOrderBook book = new LimitOrderBook(MARKET);
        UUID buyer = UUID.randomUUID();
        UUID seller = UUID.randomUUID();
        UUID bidId = UUID.randomUUID();
        UUID bidHold = UUID.randomUUID();

        book.process(new MatchCommand.PlaceOrder(
                bidId, buyer, bidHold, OrderSide.BID, OrderType.LIMIT, StpMode.CANCEL_TAKER, 100L, 10L, 1L, T0));
        book.process(limitAsk(UUID.randomUUID(), seller, 100L, 4L, 2L));

        MatchOutcome canceled = book.process(new MatchCommand.CancelOrder(bidId, 3L, T0));
        assertThat(canceled.applied()).isTrue();
        assertThat(canceled.status()).isEqualTo(OrderStatus.CANCELED);
        assertThat(canceled.filledQuantity()).isEqualTo(4L);
        assertThat(canceled.remainingQuantity()).isEqualTo(6L);
        assertThat(canceled.releasedHoldIds()).containsExactly(bidHold);
        assertThat(canceled.events()).singleElement().satisfies(ev -> {
            OrderBookDeltaV1 delta = (OrderBookDeltaV1) ev;
            assertThat(delta.side()).isEqualTo(OrderSide.BID);
            assertThat(delta.priceMicros()).isEqualTo(100L);
            assertThat(delta.newTotalQuantityAtLevel()).isZero();
        });
        assertThat(book.containsOrder(bidId)).isFalse();
        assertThat(book.bestBidPriceMicros()).isNull();

        MatchOutcome missing = book.process(new MatchCommand.CancelOrder(bidId, 4L, T0));
        assertThat(missing.applied()).isFalse();
        assertThat(missing.status()).isEqualTo(OrderStatus.CANCELED);
        assertThat(missing.events()).isEmpty();
        assertThat(missing.releasedHoldIds()).isEmpty();

        // Missing cancel must not reject next command even if caller reuses seq 4
        MatchOutcome next = book.process(limitAsk(UUID.randomUUID(), seller, 105L, 2L, 4L));
        assertThat(next.applied()).isTrue();

        // Cancel one ASK in a multi-order level keeps remaining level quantity accurate
        UUID askA = UUID.randomUUID();
        UUID askB = UUID.randomUUID();
        book.process(limitAsk(askA, seller, 110L, 3L, 5L));
        book.process(limitAsk(askB, seller, 110L, 4L, 6L));
        MatchOutcome cancelAsk = book.process(new MatchCommand.CancelOrder(askA, 7L, T0));
        assertThat(cancelAsk.applied()).isTrue();
        assertThat(cancelAsk.releasedHoldIds()).isEmpty();
        assertThat(cancelAsk.events()).singleElement().satisfies(ev -> {
            OrderBookDeltaV1 delta = (OrderBookDeltaV1) ev;
            assertThat(delta.side()).isEqualTo(OrderSide.ASK);
            assertThat(delta.newTotalQuantityAtLevel()).isEqualTo(4L);
        });
        assertThat(book.containsOrder(askB)).isTrue();
    }

    @Test
    void selfTradePreventionVariantsBehaveDeterministically() {
        UUID traderA = UUID.randomUUID();
        UUID traderB = UUID.randomUUID();

        // 1. CANCEL_TAKER after partial fill against traderB keeps traderA maker intact and drops taker remainder
        LimitOrderBook takerBook = new LimitOrderBook(MARKET);
        UUID makerB = UUID.randomUUID();
        UUID makerA = UUID.randomUUID();
        takerBook.process(limitAsk(makerB, traderB, 100L, 3L, 1L));
        takerBook.process(limitAsk(makerA, traderA, 100L, 5L, 2L));

        UUID takerId = UUID.randomUUID();
        MatchOutcome cancelTakerPartial = takerBook.process(new MatchCommand.PlaceOrder(
                takerId,
                traderA,
                UUID.randomUUID(),
                OrderSide.BID,
                OrderType.LIMIT,
                StpMode.CANCEL_TAKER,
                100L,
                10L,
                3L,
                T0));
        assertThat(cancelTakerPartial.status()).isEqualTo(OrderStatus.PARTIALLY_FILLED);
        assertThat(cancelTakerPartial.filledQuantity()).isEqualTo(3L);
        assertThat(cancelTakerPartial.remainingQuantity()).isEqualTo(7L);
        assertThat(takerBook.containsOrder(makerA)).isTrue();
        assertThat(takerBook.containsOrder(takerId)).isFalse();
        assertThat(cancelTakerPartial.events().stream().filter(OrderBookDeltaV1.class::isInstance))
                .singleElement()
                .satisfies(ev -> assertThat(((OrderBookDeltaV1) ev).newTotalQuantityAtLevel())
                        .isEqualTo(5L));

        // 2. CANCEL_TAKER with 0 fills returns REJECTED_STP
        MatchOutcome cancelTakerZero = takerBook.process(new MatchCommand.PlaceOrder(
                UUID.randomUUID(),
                traderA,
                UUID.randomUUID(),
                OrderSide.BID,
                OrderType.LIMIT,
                StpMode.CANCEL_TAKER,
                100L,
                2L,
                4L,
                T0));
        assertThat(cancelTakerZero.status()).isEqualTo(OrderStatus.REJECTED_STP);
        assertThat(cancelTakerZero.events()).isEmpty();

        // 3. CANCEL_MAKER cancels resting BID maker, releases maker holdId, continues to traderB, and rests remainder
        LimitOrderBook makerBook = new LimitOrderBook(MARKET);
        UUID bidHoldA = UUID.randomUUID();
        UUID bidA = UUID.randomUUID();
        UUID bidHoldB = UUID.randomUUID();
        UUID bidB = UUID.randomUUID();
        makerBook.process(new MatchCommand.PlaceOrder(
                bidA, traderA, bidHoldA, OrderSide.BID, OrderType.LIMIT, StpMode.CANCEL_TAKER, 120L, 4L, 1L, T0));
        makerBook.process(new MatchCommand.PlaceOrder(
                bidB, traderB, bidHoldB, OrderSide.BID, OrderType.LIMIT, StpMode.CANCEL_TAKER, 110L, 3L, 2L, T0));

        UUID askTaker = UUID.randomUUID();
        MatchOutcome cancelMaker = makerBook.process(new MatchCommand.PlaceOrder(
                askTaker, traderA, null, OrderSide.ASK, OrderType.LIMIT, StpMode.CANCEL_MAKER, 100L, 5L, 3L, T0));
        assertThat(cancelMaker.status()).isEqualTo(OrderStatus.PARTIALLY_FILLED);
        assertThat(cancelMaker.filledQuantity()).isEqualTo(3L);
        assertThat(cancelMaker.remainingQuantity()).isEqualTo(2L);
        assertThat(cancelMaker.releasedHoldIds()).containsExactly(bidHoldA);
        assertThat(makerBook.containsOrder(bidA)).isFalse();
        assertThat(makerBook.containsOrder(bidB)).isFalse();
        assertThat(makerBook.containsOrder(askTaker)).isTrue();
        assertThat(makerBook.bestAskPriceMicros()).isEqualTo(100L);

        // 4. CANCEL_BOTH removes resting BID maker, releases holdId, and drops incoming ASK without resting
        LimitOrderBook bothBook = new LimitOrderBook(MARKET);
        UUID bothBidHold = UUID.randomUUID();
        UUID bothBidId = UUID.randomUUID();
        bothBook.process(new MatchCommand.PlaceOrder(
                bothBidId,
                traderA,
                bothBidHold,
                OrderSide.BID,
                OrderType.LIMIT,
                StpMode.CANCEL_TAKER,
                120L,
                4L,
                1L,
                T0));
        UUID bothAskId = UUID.randomUUID();
        MatchOutcome cancelBoth = bothBook.process(new MatchCommand.PlaceOrder(
                bothAskId, traderA, null, OrderSide.ASK, OrderType.LIMIT, StpMode.CANCEL_BOTH, 120L, 6L, 2L, T0));
        assertThat(cancelBoth.status()).isEqualTo(OrderStatus.REJECTED_STP);
        assertThat(cancelBoth.releasedHoldIds()).containsExactly(bothBidHold);
        assertThat(bothBook.openOrderCount()).isZero();

        // 5. CANCEL_BOTH after partial fill against traderB still evicts traderA maker and drops taker remainder
        UUID partialBidB = UUID.randomUUID();
        UUID partialBidA = UUID.randomUUID();
        UUID partialHoldB = UUID.randomUUID();
        UUID partialHoldA = UUID.randomUUID();
        bothBook.process(new MatchCommand.PlaceOrder(
                partialBidB,
                traderB,
                partialHoldB,
                OrderSide.BID,
                OrderType.LIMIT,
                StpMode.CANCEL_TAKER,
                130L,
                2L,
                3L,
                T0));
        bothBook.process(new MatchCommand.PlaceOrder(
                partialBidA,
                traderA,
                partialHoldA,
                OrderSide.BID,
                OrderType.LIMIT,
                StpMode.CANCEL_TAKER,
                130L,
                4L,
                4L,
                T0));
        UUID partialAskTaker = UUID.randomUUID();
        MatchOutcome cancelBothAfterFill = bothBook.process(new MatchCommand.PlaceOrder(
                partialAskTaker,
                traderA,
                null,
                OrderSide.ASK,
                OrderType.LIMIT,
                StpMode.CANCEL_BOTH,
                120L,
                10L,
                5L,
                T0));
        assertThat(cancelBothAfterFill.status()).isEqualTo(OrderStatus.PARTIALLY_FILLED);
        assertThat(cancelBothAfterFill.filledQuantity()).isEqualTo(2L);
        assertThat(cancelBothAfterFill.remainingQuantity()).isEqualTo(8L);
        assertThat(cancelBothAfterFill.releasedHoldIds()).containsExactly(partialHoldA);
        assertThat(bothBook.containsOrder(partialAskTaker)).isFalse();
        assertThat(bothBook.openOrderCount()).isZero();
    }

    private static MatchCommand.PlaceOrder limitBid(
            UUID orderId, UUID accountId, long priceMicros, long quantity, long seq) {
        return new MatchCommand.PlaceOrder(
                orderId,
                accountId,
                UUID.randomUUID(),
                OrderSide.BID,
                OrderType.LIMIT,
                StpMode.CANCEL_TAKER,
                priceMicros,
                quantity,
                seq,
                T0.plusMillis(seq));
    }

    private static MatchCommand.PlaceOrder limitAsk(
            UUID orderId, UUID accountId, long priceMicros, long quantity, long seq) {
        return new MatchCommand.PlaceOrder(
                orderId,
                accountId,
                null,
                OrderSide.ASK,
                OrderType.LIMIT,
                StpMode.CANCEL_TAKER,
                priceMicros,
                quantity,
                seq,
                T0.plusMillis(seq));
    }
}
