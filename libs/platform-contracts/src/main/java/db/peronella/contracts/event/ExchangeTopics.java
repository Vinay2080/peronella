package db.peronella.contracts.event;

/**
 * Canonical Kafka topic names and event-type discriminators for the Intraday Electricity Exchange.
 *
 * <p>Topics are partitioned by {@code marketSymbol} so per-market deltas and trades preserve strict
 * causal order across producers and consumers.
 */
public final class ExchangeTopics {

    /** Topic carrying {@link TradeExecutedV1} events partitioned by {@code marketSymbol}. */
    public static final String TRADES_V1 = "exchange.trades.v1";

    /** Dead-letter topic for poisoned or retry-exhausted {@link TradeExecutedV1} records. */
    public static final String TRADES_V1_DLT = "exchange.trades.v1.DLT";

    /** Topic carrying {@link OrderBookDeltaV1} L2 depth updates partitioned by {@code marketSymbol}. */
    public static final String ORDERBOOK_DELTAS_V1 = "exchange.orderbook-deltas.v1";

    /** Topic carrying {@link MarketHaltedV1} circuit-breaker events partitioned by {@code marketSymbol}. */
    public static final String MARKET_EVENTS_V1 = "exchange.market-events.v1";

    private ExchangeTopics() {}
}
