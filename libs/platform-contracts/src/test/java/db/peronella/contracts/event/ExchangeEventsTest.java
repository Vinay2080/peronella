package db.peronella.contracts.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class ExchangeEventsTest {

    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    @Test
    void tradeExecutedV1RoundTripsJsonAndExposesVersionedEventType() {
        TradeExecutedV1 event = new TradeExecutedV1(
                UUID.randomUUID(),
                Instant.parse("2026-12-07T17:00:00Z"),
                UUID.randomUUID(),
                "H100-80G-US-EAST-1HR",
                42L,
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                2_495_000L,
                4L,
                9_980_000L);

        assertEquals(TradeExecutedV1.EVENT_TYPE, event.eventType());

        String json = JSON_MAPPER.writeValueAsString(event);
        TradeExecutedV1 restored = JSON_MAPPER.readValue(json, TradeExecutedV1.class);
        assertEquals(event, restored);
    }

    @Test
    void tradeExecutedV1RejectsSelfTradeOverflowAndMismatchedNotional() {
        UUID sameAccount = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-07T17:00:00Z");

        assertThrows(
                IllegalArgumentException.class,
                () -> new TradeExecutedV1(
                        UUID.randomUUID(),
                        now,
                        UUID.randomUUID(),
                        "H100-80G-US-EAST-1HR",
                        1L,
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        sameAccount,
                        sameAccount,
                        UUID.randomUUID(),
                        1_000_000L,
                        2L,
                        2_000_000L));

        assertThrows(
                ArithmeticException.class,
                () -> new TradeExecutedV1(
                        UUID.randomUUID(),
                        now,
                        UUID.randomUUID(),
                        "H100-80G-US-EAST-1HR",
                        1L,
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        Long.MAX_VALUE,
                        2L,
                        1L));

        assertThrows(
                IllegalArgumentException.class,
                () -> new TradeExecutedV1(
                        UUID.randomUUID(),
                        now,
                        UUID.randomUUID(),
                        "H100-80G-US-EAST-1HR",
                        1L,
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        1_000_000L,
                        2L,
                        1_999_999L));
    }

    @Test
    void orderBookDeltaV1AllowsZeroQuantityRemovalAndRoundTripsJson() {
        OrderBookDeltaV1 delta = new OrderBookDeltaV1(
                UUID.randomUUID(),
                Instant.parse("2026-12-07T17:00:00Z"),
                "H100-80G-US-EAST-1HR",
                7L,
                OrderSide.BID,
                2_495_000L,
                0L);

        assertEquals(OrderBookDeltaV1.EVENT_TYPE, delta.eventType());

        String json = JSON_MAPPER.writeValueAsString(delta);
        OrderBookDeltaV1 restored = JSON_MAPPER.readValue(json, OrderBookDeltaV1.class);
        assertEquals(delta, restored);

        assertThrows(
                IllegalArgumentException.class,
                () -> new OrderBookDeltaV1(
                        UUID.randomUUID(),
                        Instant.parse("2026-12-07T17:00:00Z"),
                        "H100-80G-US-EAST-1HR",
                        7L,
                        OrderSide.ASK,
                        2_495_000L,
                        -1L));
    }

    @Test
    void marketHaltedV1ValidatesInvariantsAndRoundTripsJson() {
        MarketHaltedV1 halted = new MarketHaltedV1(
                UUID.randomUUID(),
                Instant.parse("2026-12-07T17:00:00Z"),
                "H100-80G-US-EAST-1HR",
                9L,
                "5m price swing exceeded 15% circuit breaker threshold",
                30_000L);

        assertEquals(MarketHaltedV1.EVENT_TYPE, halted.eventType());

        String json = JSON_MAPPER.writeValueAsString(halted);
        MarketHaltedV1 restored = JSON_MAPPER.readValue(json, MarketHaltedV1.class);
        assertEquals(halted, restored);

        assertThrows(
                IllegalArgumentException.class,
                () -> new MarketHaltedV1(
                        UUID.randomUUID(),
                        Instant.parse("2026-12-07T17:00:00Z"),
                        "H100-80G-US-EAST-1HR",
                        9L,
                        "   ",
                        30_000L));
    }
}
