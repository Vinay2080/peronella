package db.peronella.matching.domain;

/** Deterministic terminal or resting outcome produced by processing a matching command. */
public enum OrderStatus {
    ACCEPTED,
    PARTIALLY_FILLED,
    FILLED,
    CANCELED,
    REJECTED_STP,
    REJECTED_NO_LIQUIDITY,
    REJECTED_MARKET_HALTED
}
