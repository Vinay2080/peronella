package db.peronella.matching.domain;

/**
 * Self-Trade Prevention (STP) policy applied when an aggressive incoming order would match a
 * resting order from the same {@code accountId}.
 */
public enum StpMode {
    /** Cancels the incoming taker order (default) and leaves the resting maker intact. */
    CANCEL_TAKER,
    /** Cancels the resting maker order, releases its hold, and continues matching the taker. */
    CANCEL_MAKER,
    /** Cancels both the resting maker and incoming taker orders and halts further matching. */
    CANCEL_BOTH
}
