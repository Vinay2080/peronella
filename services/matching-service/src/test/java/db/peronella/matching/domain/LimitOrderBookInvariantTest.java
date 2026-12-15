package db.peronella.matching.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import db.peronella.contracts.event.DomainEvent;
import db.peronella.contracts.event.OrderSide;
import db.peronella.contracts.event.TradeExecutedV1;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LimitOrderBookInvariantTest {

    private static final String MARKET = "H100-80G-US-EAST-1HR";
    private static final Instant T0 = Instant.parse("2026-12-16T00:00:00Z");

    @Test
    void failedOverflowAppendDoesNotAdvanceLastMarketSeq() {
        LimitOrderBook book = new LimitOrderBook(MARKET);
        UUID account = UUID.randomUUID();

        book.process(new MatchCommand.PlaceOrder(
                UUID.randomUUID(),
                account,
                null,
                OrderSide.ASK,
                OrderType.LIMIT,
                StpMode.CANCEL_TAKER,
                1L,
                Long.MAX_VALUE,
                1L,
                T0));

        assertThatThrownBy(() -> book.process(new MatchCommand.PlaceOrder(
                        UUID.randomUUID(),
                        account,
                        null,
                        OrderSide.ASK,
                        OrderType.LIMIT,
                        StpMode.CANCEL_TAKER,
                        1L,
                        1L,
                        2L,
                        T0)))
                .isInstanceOf(ArithmeticException.class);

        MatchOutcome next = book.process(new MatchCommand.PlaceOrder(
                UUID.randomUUID(),
                account,
                null,
                OrderSide.ASK,
                OrderType.LIMIT,
                StpMode.CANCEL_TAKER,
                2L,
                1L,
                2L,
                T0));
        assertThat(next.applied()).isTrue();
        assertThat(next.status()).isEqualTo(OrderStatus.ACCEPTED);
    }

    @Test
    void deterministicReplayAndRandomizedBookInvariantsHold() {
        LimitOrderBook bookA = new LimitOrderBook(MARKET);
        LimitOrderBook bookB = new LimitOrderBook(MARKET);
        Random random = new Random(42L);
        UUID[] accounts = {UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()};
        List<StpMode> stpModes = List.of(StpMode.CANCEL_TAKER, StpMode.CANCEL_MAKER, StpMode.CANCEL_BOTH);
        List<UUID> placedIds = new ArrayList<>();

        for (long seq = 1; seq <= 250; seq++) {
            MatchCommand cmd;
            if (!placedIds.isEmpty() && random.nextInt(4) == 0) {
                UUID target = placedIds.get(random.nextInt(placedIds.size()));
                cmd = new MatchCommand.CancelOrder(target, seq, T0.plusMillis(seq));
            } else {
                UUID orderId = UUID.nameUUIDFromBytes(("order-" + seq).getBytes(StandardCharsets.UTF_8));
                UUID account = accounts[random.nextInt(accounts.length)];
                OrderSide side = random.nextBoolean() ? OrderSide.BID : OrderSide.ASK;
                OrderType type = random.nextInt(5) == 0 ? OrderType.MARKET : OrderType.LIMIT;
                StpMode stp = stpModes.get(random.nextInt(stpModes.size()));
                long price = type == OrderType.MARKET ? 0L : 95L + random.nextInt(12);
                long qty = 1L + random.nextInt(8);
                UUID hold = side == OrderSide.BID ? UUID.randomUUID() : null;
                cmd = new MatchCommand.PlaceOrder(
                        orderId, account, hold, side, type, stp, price, qty, seq, T0.plusMillis(seq));
                placedIds.add(orderId);
            }

            MatchOutcome outA = bookA.process(cmd);
            MatchOutcome outB = bookB.process(cmd);
            assertThat(outA).isEqualTo(outB);

            for (DomainEvent event : outA.events()) {
                if (event instanceof TradeExecutedV1 trade) {
                    assertThat(trade.makerAccountId()).isNotEqualTo(trade.takerAccountId());
                    assertThat(trade.totalNotionalMicros()).isEqualTo(trade.priceMicros() * trade.quantity());
                }
            }
            assertBookInvariants(bookA);
        }

        assertThat(bookA.snapshot()).isEqualTo(bookB.snapshot());
    }

    private static void assertBookInvariants(LimitOrderBook book) {
        Long bestBid = book.bestBidPriceMicros();
        Long bestAsk = book.bestAskPriceMicros();
        if (bestBid != null && bestAsk != null) {
            assertThat(bestBid).isLessThan(bestAsk);
        }
        LimitOrderBook.BookSnapshot snapshot = book.snapshot();
        int totalOrders = 0;
        for (LimitOrderBook.PriceLevelSnapshot level : snapshot.bids()) {
            long sum = level.orders().stream()
                    .mapToLong(LimitOrderBook.OrderSnapshot::remainingQuantity)
                    .sum();
            assertThat(level.totalQuantity()).isEqualTo(sum).isPositive();
            totalOrders += level.orders().size();
        }
        for (LimitOrderBook.PriceLevelSnapshot level : snapshot.asks()) {
            long sum = level.orders().stream()
                    .mapToLong(LimitOrderBook.OrderSnapshot::remainingQuantity)
                    .sum();
            assertThat(level.totalQuantity()).isEqualTo(sum).isPositive();
            totalOrders += level.orders().size();
        }
        assertThat(book.openOrderCount()).isEqualTo(totalOrders);
    }
}
