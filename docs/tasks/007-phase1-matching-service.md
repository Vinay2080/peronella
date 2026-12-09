# Phase 1 Overview: `services/matching-service` (Limit Order Book, WAL & Outbox)

- **Roadmap:** [`000-phase-roadmap.md`](./000-phase-roadmap.md) · **Visual Guide:** [`phase1-matching-workflows.html`](../guides/phase1-matching-workflows.html)
- **Target Module:** `services/matching-service` (port `8082`, DB `matching_db`, Hexagonal `domain/`, `application/`, `adapter/`)
- **Status:** `[ ]` In Progress (build strictly one sub-phase at a time)

## Locked Design Decisions (Developer-Approved)
1. **Single-Writer Concurrency:** Partitioned single-thread executor per `marketSymbol` (`ConcurrentHashMap<String, ExecutorService>` + `CompletableFuture`), isolating book mutations with zero internal locks.
2. **WAL & Crash Consistency:** Command-sourced `wal_entries` + `outbox_events` committed synchronously in one `matching_db` transaction before acknowledging HTTP requests; persistence failure reloads market state from WAL; startup replays WAL deterministically.
3. **Self-Trade Prevention (STP):** Default `CANCEL_TAKER`, with optional per-order `StpMode` (`CANCEL_TAKER`, `CANCEL_MAKER`, `CANCEL_BOTH`).
4. **Volatility Circuit Breaker:** Fixed-size circular ring buffer per `marketSymbol` monitoring sliding-window price swings (basis-point threshold); trips `MarketHaltedV1`, rejects orders (`409`/`503` `ProblemDetail`) until `haltedUntil`, and auto-resumes.
5. **Escrow Boundary:** Hexagonal `EscrowPort` defined in `application/port/out/` with a deterministic local stub adapter in Phase 1 (swapped to HTTP `RestClient` -> `settlement-ledger-service:8083` in Phase 2).

## Bite-Sized Sub-Phases

| ID | Sub-Phase | Core Classes | Status |
| --- | --- | --- | --- |
| `007a` | [Module Scaffold, Config & Hexagonal ArchUnit](./007a-matching-scaffold-and-archunit.md) | `MatchingServiceApplication`, `ArchitectureTest`, `BaseIntegrationTest` | `[x]` |
| `007b` | [Domain Types & O(1) `PriceLevelQueue`](./007b-matching-domain-types-and-price-queue.md) | `OrderType`, `StpMode`, `OrderStatus`, `OrderNode`, `PriceLevelQueue` | `[ ]` |
| `007c` | [`LimitOrderBook` Matching & STP](./007c-matching-limit-order-book.md) | `MatchCommand`, `MatchOutcome`, `LimitOrderBook` | `[ ]` |
| `007d` | [Ring-Buffer `VolatilityCircuitBreaker`](./007d-matching-circuit-breaker.md) | `VolatilityCircuitBreaker` + integration into `LimitOrderBook` | `[ ]` |
| `007e` | [Postgres WAL & Outbox Persistence](./007e-matching-wal-and-outbox-persistence.md) | `WalPort`, `OutboxPort`, `WalEntryEntity`, `OutboxEventEntity`, `PostgresWalAndOutboxAdapter` | `[ ]` |
| `007f` | [Single-Writer Executor, Replay & `EscrowPort`](./007f-matching-application-and-escrow-port.md) | `EscrowPort`, `StubEscrowAdapter`, `MarketPartitionExecutor`, `MatchingApplicationService` | `[ ]` |
| `007g` | [Thin Web API, OpenAPI & Gateway Route](./007g-matching-web-api-and-gateway.md) | `OrderApi`, `OrderController`, DTOs, common web/error/OpenAPI, Gateway route | `[ ]` |
| `007h` | [WAL Crash Recovery & Concurrency Proof](./007h-matching-crash-concurrency-and-signoff.md) | `WalCrashRecoveryIntegrationTest`, `ConcurrentCancelVsFillIntegrationTest`, docs sign-off | `[ ]` |
