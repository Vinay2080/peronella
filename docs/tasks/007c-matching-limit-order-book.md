# Sub-Phase 007c: `LimitOrderBook` Matching, Price-Time Priority & STP

- **Parent Phase:** [Phase 1 Overview](./007-phase1-matching-service.md)
- **Status:** `[x]` Complete — Verified (`spotlessApply` + `check`; awaiting sign-off)

## 1. What We Are Building (Pure Java `domain/`, 3 Main Classes)
- `MatchCommand.java` (sealed command interface with immutable `PlaceOrder` and `CancelOrder` records holding deterministic `orderId`, `marketSeq`, `occurredAt`)
- `MatchOutcome.java` (immutable result record returning `status`, `filledQuantity`, `remainingQuantity`, generated `List<DomainEvent>` — `TradeExecutedV1` & `OrderBookDeltaV1` — and any released maker `holdId`s)
- `LimitOrderBook.java` (`TreeMap<Long, PriceLevelQueue>` for descending bids & ascending asks + `HashMap<UUID, OrderNode>` order index + `snapshot()` for crash-recovery equality checks)
- **Unit Tests:** `LimitOrderBookTest.java`, `LimitOrderBookInvariantTest.java`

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

## 5. Locked Decisions & Implementation Notes
- **Separate Event Sequences:** `LimitOrderBook` maintains independent `nextTradeSequence` (`TradeExecutedV1`) and `nextDeltaSequence` (`OrderBookDeltaV1`) counters starting at `1L`, enabling independent gap detection per Kafka topic (`exchange.trades.v1` vs `exchange.orderbook-deltas.v1`).
- **Deterministic Replay UUIDs:** `tradeId` and `eventId` are derived via `UUID.nameUUIDFromBytes` with distinct prefixes (`trade:`, `trade-event:`, `delta-event:`) scoped by `marketSymbol` and sequence number so WAL replay reproduces byte-identical events and `BookSnapshot`s.
- **Book Data Structures & `applied=false` Cancel:** `bids` uses `new TreeMap<>(Comparator.reverseOrder())` and `asks` uses natural ascending `new TreeMap<>()`, typed as `NavigableMap` to satisfy ErrorProne `NonApiType`. Missing `CancelOrder` returns `MatchOutcome.notApplied()` (`applied = false`, `status = CANCELED`, empty events/holds) without advancing `lastMarketSeq`.
- **Command Validation & Overflow Safety:** `MatchCommand.PlaceOrder` enforces `BID` non-null `holdId` even on `MARKET` orders (required by `TradeExecutedV1`), requires `priceMicros == 0` on `MARKET` orders, and checks `priceMicros <= Long.MAX_VALUE / quantity` on `LIMIT` orders. `lastMarketSeq` advances only after `finalizeOrderPlacement` completes so a failed `PriceLevelQueue.append` overflow leaves `lastMarketSeq` untouched.
- **Snapshot Immutability:** `BookSnapshot` and `PriceLevelSnapshot` defensively copy lists with `List.copyOf` in compact constructors to prevent mutable collection escape (SpotBugs `EI_EXPOSE_REP`/`EI_EXPOSE_REP2`).
