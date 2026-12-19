# Master Phase Roadmap — Peronella Intraday Electricity Exchange

> **Source of Truth:** [`docs/product-spec.md`](../product-spec.md) · **Workflow Rules:** [`docs/tasks/README.md`](./README.md) · **Post-Phase-4 Backlog:** [`docs/backlog.md`](../backlog.md)
> Build strictly **one phase and one sub-phase at a time**. Future phases stay high-level until the active phase is signed off.

---

## Platform Phases

| Phase | Scope | Spec / Sub-Phases | Status |
| --- | --- | --- | --- |
| **Phase 0** | Lock North Star, Apache Kafka (KRaft) + UI in `compose.yaml`, isolated Postgres DBs (`matching_db`, `ledger_db`, `market_data_db`), and immutable event contracts (`TradeExecutedV1`, `OrderBookDeltaV1`, `MarketHaltedV1`) | [`006-phase0-kafka-and-contracts.md`](./006-phase0-kafka-and-contracts.md) | `[x]` Complete |
| **Phase 1** | **`services/matching-service`** (`:8082`, `matching_db`) — Hexagonal Limit Order Book, STP, circular ring-buffer circuit breaker, single-writer executor, WAL + Outbox, Web API, Gateway route `/api/v1/orders/**` | [`007-phase1-matching-service.md`](./007-phase1-matching-service.md) (`007a`–`007h`) | `[ ]` **ACTIVE** |
| **Phase 2** | **Outbox Relay & `services/settlement-ledger-service`** (`:8083`, `ledger_db`) — `FOR UPDATE SKIP LOCKED` Kafka relay + trace propagation, double-entry ledger, canonical lock ordering, idempotent escrow & Kafka consumer, `.DLT` + replay | *Sub-phases created after Phase 1 sign-off* | `[ ]` Planned |
| **Phase 3** | **`services/market-data-service`** (`:8084`, `market_data_db`) — CQRS L2 depth projections, `sequenceNumber` gap detector + snapshot resync, rolling 1m/5m OHLCV & VWAP ring buffers, SSE stream via `api-gateway` | *Sub-phases created after Phase 2 sign-off* | `[ ]` Planned |
| **Phase 4** | **Chaos Tests, `k6` Load Benchmarks & Final ADRs** — Multi-service failure/recovery suite, `k6` latency & throughput benchmarks in `README.md`, core ADRs in `docs/decisions/`, `docs/bug-log.md` audit | *Sub-phases created after Phase 3 sign-off* | `[ ]` Planned |

---

## Active Phase Quick Tracker — Phase 1 (`services/matching-service`)

Visual companion: [`docs/guides/phase1-matching-workflows.html`](../guides/phase1-matching-workflows.html)

- [x] **007a:** [Module Scaffold, Config & Hexagonal ArchUnit Gate](./007a-matching-scaffold-and-archunit.md)
- [x] **007b:** [Domain Value Types & O(1) `PriceLevelQueue`](./007b-matching-domain-types-and-price-queue.md)
- [x] **007c:** [`LimitOrderBook` Matching, Price-Time Priority & STP](./007c-matching-limit-order-book.md)
- [ ] **007d:** [Circular Ring-Buffer `VolatilityCircuitBreaker`](./007d-matching-circuit-breaker.md)
- [ ] **007e:** [Postgres WAL & Outbox Flyway Schema, Entities & Adapter](./007e-matching-wal-and-outbox-persistence.md)
- [ ] **007f:** [`MarketPartitionExecutor`, `MatchingApplicationService`, Replay & `EscrowPort`](./007f-matching-application-and-escrow-port.md)
- [ ] **007g:** [Thin Web API (`OrderApi`, `OrderController`), OpenAPI & Gateway Route](./007g-matching-web-api-and-gateway.md)
- [ ] **007h:** [WAL Crash-Recovery & Virtual-Thread Concurrency Tests + Phase 1 Sign-Off](./007h-matching-crash-concurrency-and-signoff.md)
