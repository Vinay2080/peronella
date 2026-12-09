# Sub-Phase 007d: Circular Ring-Buffer `VolatilityCircuitBreaker`

- **Parent Phase:** [Phase 1 Overview](./007-phase1-matching-service.md)
- **Status:** `[ ]` Not Started

## 1. What We Are Building (Pure Java `domain/`, 1 New Class + Book Wiring)
- `VolatilityCircuitBreaker.java` (fixed-size circular ring buffer recording `(priceMicros, occurredAt)` per trade, sliding time-window basis-point swing detector, and `haltedUntil` cooldown state)
- Update `LimitOrderBook.java` (inject `VolatilityCircuitBreaker`, reject orders with `REJECTED_MARKET_HALTED` while active, and emit `MarketHaltedV1` when a trade trips the threshold)
- **Unit Test:** `VolatilityCircuitBreakerTest.java` + circuit-breaker tests in `LimitOrderBookTest.java`

## 2. Plain-English Explanation & Concepts Taught
- **Bounded Circular Ring Buffer:** Uses a pre-allocated fixed-size array with `(head + count) % capacity` indexing — $O(1)$ insert, **zero heap allocations or GC churn** under high trade volume.
- **Basis-Point Swing Guard:** Compares `((maxPrice - minPrice) * 10_000) / minPrice` across active trades inside the sliding window (e.g., 60s). When the swing exceeds the threshold (e.g., `1500` bps = 15%), the market trips into `HALTED` until `occurredAt + haltDurationMillis`, then auto-resumes when the clock passes `haltedUntil`.

## 3. Edge Cases to Think Through
- **Wrap-around overwrite:** Pushing `capacity + 10` trades overwrites the oldest slots cleanly without shifting elements or losing the window min/max.
- **Window expiration:** Old trades outside `[now - windowMillis, now]` must be ignored so a calm market an hour later doesn't trip against stale prices.
- **Exact resume boundary:** Order arriving at `occurredAt == haltedUntil` auto-resumes matching and clears stale pre-halt ring buffer entries so the very next trade doesn't immediately re-trip on pre-halt prices!
- **Deterministic replay:** Passing the same `Instant` from `MatchCommand` (never `Instant.now()` inside `domain/`) keeps WAL crash recovery 100% deterministic.

## 4. Verification & Sign-Off Gate
- Run: `.\gradlew.bat :services:matching-service:spotlessApply :services:matching-service:check`
- **Review Gate:** Verify ring-buffer wrap-around and auto-resume determinism before moving to [`007e`](./007e-matching-wal-and-outbox-persistence.md).
