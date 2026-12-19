# Sub-Phase 007f: `MarketPartitionExecutor`, `MatchingApplicationService`, Replay & `EscrowPort`

- **Parent Phase:** [Phase 1 Overview](./007-phase1-matching-service.md)
- **Status:** `[ ]` Not Started

## 1. What We Are Building (`application/` + Escrow Stub, 4 Main Classes)
- `application/port/out/EscrowPort.java` (`reserveHold`, `releaseHold` interface)
- `adapter/out/escrow/StubEscrowAdapter.java` (Phase 1 local deterministic stub — swapped for `RestClient` in Phase 2)
- `application/MarketPartitionExecutor.java` (single-thread executor per `marketSymbol` using `ConcurrentHashMap` + `CompletableFuture`, plus clean `AutoCloseable` / `@PreDestroy` shutdown)
- `application/MatchingApplicationService.java` (assigns `orderId`/`marketSeq`/`occurredAt`, reserves/releases escrow, executes `LimitOrderBook`, commits WAL + Outbox in one `@Transactional` boundary, reloads market from WAL if DB commit fails, and replays `wal_entries` on startup)
- **Unit/Integration Tests:** `MatchingApplicationServiceTest.java` (stubbed DB failure rollback/WAL-reload test + startup replay test)

## 2. Plain-English Explanation & Concepts Taught
- **Single-Writer Partitioning:** Every request for `PWR-BASE-ERCOT-1H` runs sequentially on that market's dedicated worker thread, while other electricity markets execute concurrently on separate threads.
- **Memory-DB Consistency:** If `LimitOrderBook` mutates in memory and the Postgres `WAL + Outbox` transaction throws an exception, `MatchingApplicationService` reloads that market's `LimitOrderBook` directly from `wal_entries` so RAM and DB never diverge.
- **Startup WAL Replay:** On `ApplicationReadyEvent`, `MatchingApplicationService` replays all `wal_entries` in `market_seq` order through fresh `LimitOrderBook` instances **without** emitting duplicate `outbox_events`.

## 3. Edge Cases to Think Through
- **DB write failure mid-command:** Book in RAM must revert cleanly via WAL reload so an unpersisted order does not linger as phantom liquidity.
- **Startup order index:** Replaying `wal_entries` must also rebuild the `orderId -> marketSymbol` lookup map so `DELETE /api/v1/orders/{orderId}` works after a pod restart.
- **Escrow release on rejection/cancel:** If a bid is canceled or rejected (`REJECTED_STP`, `REJECTED_NO_LIQUIDITY`, `REJECTED_MARKET_HALTED`), `EscrowPort.releaseHold(...)` is invoked cleanly.
- **Graceful shutdown:** In-flight queued market tasks finish cleanly before executor threads terminate.

## 4. Verification & Sign-Off Gate
- Run: `.\gradlew.bat :services:matching-service:spotlessApply :services:matching-service:check`
- **Review Gate:** Trace the failure-reload path and startup replay loop before moving to [`007g`](./007g-matching-web-api-and-gateway.md).
