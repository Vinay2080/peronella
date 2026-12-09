# Sub-Phase 007c: `LimitOrderBook` Matching, Price-Time Priority & STP

- **Parent Phase:** [Phase 1 Overview](./007-phase1-matching-service.md)
- **Status:** `[ ]` Not Started

## 1. What We Are Building (Pure Java `domain/`, 3 Main Classes)
- `MatchCommand.java` (sealed command interface with immutable `PlaceOrder` and `CancelOrder` records holding deterministic `orderId`, `marketSeq`, `occurredAt`)
- `MatchOutcome.java` (immutable result record returning `status`, `filledQuantity`, `remainingQuantity`, generated `List<DomainEvent>` — `TradeExecutedV1` & `OrderBookDeltaV1` — and any released maker `holdId`s)
- `LimitOrderBook.java` (`TreeMap<Long, PriceLevelQueue>` for descending bids & ascending asks + `HashMap<UUID, OrderNode>` order index + `snapshot()` for crash-recovery equality checks)
- **Unit Test:** `LimitOrderBookTest.java`

## 2. Plain-English Explanation & Concepts Taught
- **Price-Time Priority (`O(log P)` + `O(1)`):** `TreeMap` gives the best opposing price (`firstEntry()`) in $O(\log P)$ where $P$ is distinct price levels, and `PriceLevelQueue` fills resting makers in strict FIFO arrival order in $O(1)$.
- **Maker vs Taker Price:** Trades execute at the **resting maker's price**, never the aggressive taker's limit price (standard continuous double-auction price improvement).
- **Self-Trade Prevention (`StpMode`):** Checks `incoming.accountId.equals(maker.accountId)` *before* filling (`CANCEL_TAKER` default, plus `CANCEL_MAKER` and `CANCEL_BOTH`).

## 3. Edge Cases to Think Through
- **Multi-level partial sweep:** Aggressive buy sweeps 2 partial ask levels and rests the remaining quantity at its limit price (or cancels remainder if `MARKET` order).
- **Empty book / crossed-price check:** After every command, `bestBid < bestAsk` must strictly hold (crossed books never persist).
- **Market order with zero liquidity:** Returns `REJECTED_NO_LIQUIDITY` with zero trades and zero resting nodes.
- **Cancel-after-partial-fill:** Canceling a partially filled resting order decrements `totalQuantity` at that price level, removes empty price levels from `TreeMap`, and emits `OrderBookDeltaV1(..., 0L)` when the level empties.
- **STP variants:** `CANCEL_TAKER` preserves maker queue position; `CANCEL_MAKER` removes maker and continues sweeping; `CANCEL_BOTH` stops after canceling both.

## 4. Verification & Sign-Off Gate
- Run: `.\gradlew.bat :services:matching-service:spotlessApply :services:matching-service:check`
- **Review Gate:** Trace a multi-level fill + STP scenario in `LimitOrderBookTest` before moving to [`007d`](./007d-matching-circuit-breaker.md).
