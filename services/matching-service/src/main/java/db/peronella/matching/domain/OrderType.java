package db.peronella.matching.domain;

/**
 * Execution behaviour for an incoming order in the matching engine.
 *
 * <p>{@link #LIMIT} orders execute up to their specified price and rest any unfilled remainder on the
 * book; {@link #MARKET} orders sweep resting liquidity immediately and reject or expire unfilled
 * remainders without resting.
 */
public enum OrderType {
    LIMIT,
    MARKET
}
