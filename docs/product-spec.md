# Peronella Product Specification — Intraday Electricity Exchange & Settlement Engine

> **North Star:** Every future branch, service, event contract, and test suite in `peronella` must align strictly with this specification. Build **one phase / one service at a time** — never invent off-spec services or skip invariant/concurrency tests.

## 1. Project Vision

Peronella is a production-grade, hybrid **Microservices + Event-Driven** continuous double-auction exchange for intraday wholesale electricity contracts (e.g., `PWR-BASE-ERCOT-1H`, denominated in whole megawatt-hours `MWh`). Generators (solar, wind, gas, and battery operators) list idle generation capacity as asks, and buyers (utilities, factories, and data centers) submit limit or market orders to buy power capacity.

The architecture cleanly separates **synchronous control-plane decisions** (order admission, escrow reservation, cancellation, and market-data reads) from **asynchronous event-driven settlement and fan-out** over Apache Kafka (KRaft).

### 1.1 Intentional Simplifications (Concept Scope)

Peronella is a **reference / concept architecture** focused on distributed-systems correctness, deterministic matching, double-entry accounting, and CQRS read models — not a regulated wholesale grid operator covering every settlement rule. By design:
- **Fungible Contract Symbols:** Each `marketSymbol` (e.g., `PWR-BASE-ERCOT-1H`) assumes physically identical megawatt-hours (`MWh`) delivered inside the same grid zone and load profile. Transmission congestion, nodal pricing (LMP), reactive power, and grid imbalance penalties are intentionally abstracted out of the matching engine (see [`docs/backlog.md`](./backlog.md), `BL-001`).
- **Price-Time CLOB, Not Custom PPAs:** Orders match strictly on `price` and `time` within one `marketSymbol`. Bilateral Power Purchase Agreements (PPAs), green-origin certificates (RECs), and generation-source filters (e.g., *"solar only"*) are out of scope because filtering inside `LimitOrderBook` breaks FIFO invariants and fragments liquidity; buyers discover prices from the live L2 order book and trade via `LIMIT` or `MARKET` orders.
- **Physical Dispatch & Grid Operations:** Metering, telemetry, real-time ramp rates, imbalance settlement fines, and tax/invoicing are outside Phases 1–4.

---

## 2. Domain Glossary

| Term | Definition |
| --- | --- |
| **Market Symbol** | Canonical tradable electricity contract identifier, e.g., `PWR-BASE-ERCOT-1H` (`PWR-<LOAD_PROFILE>-<GRID_ZONE>-<DURATION>`). |
| **Minor Unit (`long`)** | Fixed-point integer representation of currency/prices (e.g., tenths of a cent or cents). Floating-point types (`float`/`double`) are forbidden for money and prices. |
| **Limit Order** | Order to buy or sell a quantity of megawatt-hours (`MWh`) at a specified price or better; unfulfilled remainder rests on the book. |
| **Market Order** | Aggressive order matched immediately against best available resting liquidity across price levels (never rests on the book if liquidity is exhausted). |
| **Price-Time Priority** | Matching rule sorting bids descending / asks ascending by price, then strictly FIFO by arrival sequence at the same price level. |
| **Self-Trade Prevention (STP)** | Matching rule preventing an account's incoming order from filling against its own resting order on the opposite side. |
| **Escrow Hold** | Synchronous pre-trade reservation of buyer funds in `settlement-ledger-service` before an order enters the matching loop. |
| **Double-Entry Journal** | Immutable accounting transaction in `ledger_db` composed of balanced debit and credit legs where $\sum \text{debits} = \sum \text{credits}$ (`long` minor units). |
| **Write-Ahead Log (WAL)** | Append-only durable log in `matching_db` recording accepted commands/transitions so the in-memory order book recovers deterministically after a crash. |
| **Transactional Outbox** | `outbox_events` table written in the same local DB transaction as domain state changes and relayed asynchronously to Kafka using `FOR UPDATE SKIP LOCKED`. |
| **Sequence Number** | Strictly monotonic per-`marketSymbol` counter attached to book deltas and trades (`OrderBookDeltaV1`, `TradeExecutedV1`) enabling gap detection in downstream read models. |
| **Volatility Circuit Breaker** | Ring-buffer-backed guard that halts matching (`MarketHaltedV1`) when short-window price movement exceeds configured thresholds. |

---

## 3. Target Architecture & Service Boundaries

### 3.1 Port, Database & Architecture Allocation

| Module / Service | Port | Database | Internal Architecture | Status |
| --- | --- | --- | --- | --- |
| `libs/platform-contracts` | — | — | Plain Java immutable contracts (`ProblemDetails`, `TracingHeaders`, `DomainEvent`) | `ACTIVE` |
| `services/api-gateway` | `8080` | None | Spring Cloud Gateway Server Web MVC + filters | `ACTIVE` |
| `services/sample-service` | `8081` | `sample_db` | Vertical Slice (reference template; retired or kept as baseline) | `ACTIVE` |
| `services/matching-service` | `8082` | `matching_db` | **Hexagonal** (`domain/`, `application/`, `adapter/`) | `PLANNED` |
| `services/settlement-ledger-service` | `8083` | `ledger_db` | **Hexagonal** (`domain/`, `application/`, `adapter/`) | `PLANNED` |
| `services/market-data-service` | `8084` | `market_data_db` | **Vertical Slice** (`orderbook/`, `candles/`, `stream/`) | `PLANNED` |

### 3.2 Synchronous HTTP vs Asynchronous Kafka Contract Map

#### Synchronous HTTP (Immediate Deterministic Answer Required)
- `Client -> api-gateway (:8080) -> matching-service (:8082)`:
  - `POST /api/v1/orders` — submit limit/market order (`ACCEPTED`, `FILLED`, `PARTIALLY_FILLED`, `REJECTED_*`).
  - `DELETE /api/v1/orders/{orderId}` — cancel resting order (`CANCELED` or `ALREADY_FILLED` / `NOT_FOUND`).
- `matching-service (:8082) -> settlement-ledger-service (:8083)` (via Spring `RestClient`):
  - `POST /api/v1/ledger/holds` — idempotent escrow hold reservation before resting/matching a bid.
  - `POST /api/v1/ledger/holds/{holdId}/release` — idempotent release on rejection or order cancellation.
- `Client -> api-gateway (:8080) -> market-data-service (:8084)`:
  - `GET /api/v1/markets/{symbol}/orderbook` — L2 depth snapshot + current `sequenceNumber`.
  - `GET /api/v1/markets/{symbol}/candles` — rolling 1m / 5m OHLCV & VWAP candles.
  - `GET /api/v1/markets/{symbol}/stream` — Server-Sent Events (SSE) live depth & trade stream.

#### Asynchronous Kafka (KRaft) Events (Decoupled Side Effects & Fan-Out)
All events are immutable Java `record` types in `libs/platform-contracts` implementing `DomainEvent`:
- `TradeExecutedV1` (topic: `exchange.trades.v1`, key: `marketSymbol`):
  - **Producer:** `matching-service` (via `outbox_events`)
  - **Consumers:** `settlement-ledger-service` (double-entry settlement + `.DLT` dead-letter topic), `market-data-service` (trade tape + OHLCV/VWAP update)
- `OrderBookDeltaV1` (topic: `exchange.orderbook-deltas.v1`, key: `marketSymbol`):
  - **Producer:** `matching-service` (via `outbox_events`)
  - **Consumer:** `market-data-service` (incremental L2 projection + SSE broadcast)
- `MarketHaltedV1` (topic: `exchange.market-events.v1`, key: `marketSymbol`):
  - **Producer:** `matching-service` (via `outbox_events`)
  - **Consumers:** `market-data-service` (halt status projection & SSE notice), `settlement-ledger-service` (audit/alert visibility)

---

## 4. DSA Components, Invariants & Required Test Proof

### 4.1 `services/matching-service`
- **Core DSA:**
  - `TreeMap<Long, PriceLevelQueue>` per side (bids descending, asks ascending) for $O(\log P)$ best-price lookup.
  - Custom **intrusive doubly-linked list** (`PriceLevelQueue`) + `HashMap<OrderId, OrderNode>` index for $O(1)$ FIFO append, partial fill decrement, and cancellation.
  - **Single-writer partitioned executor** per `marketSymbol` (zero lock contention across markets, strictly serialized state transitions within a market).
  - **Circular Ring Buffer** per `marketSymbol` for sliding-window volatility circuit breaker (`MarketHaltedV1`).
- **Hard Invariants:**
  1. Price-time priority is never violated; crossed books never persist after matching completes.
  2. Fixed-point `long` minor units only; total filled quantity $\le$ order quantity; remaining quantity $\ge 0$.
  3. Self-Trade Prevention blocks same-account maker/taker fills deterministically.
  4. Crash recovery from `matching_db` WAL restores the exact in-memory order book state byte-for-byte.
  5. Cancel-vs-fill race resolves deterministically via single-writer ordering: an order is either filled or canceled, never both.
- **Required Edge-Case & Concurrency Tests:**
  - Partial fills sweeping multiple price levels + STP trigger tests (unit).
  - WAL crash-and-replay Testcontainers test verifying identical order book restoration and zero duplicate outbox settlement.
  - Concurrent virtual-thread cancel-vs-fill stress test proving single-writer determinism.

### 4.2 `services/settlement-ledger-service`
- **Core DSA & Accounting Model:**
  - **Immutable Double-Entry Ledger Engine:** Every transfer, escrow hold, release, or trade settlement appends balanced debit and credit journal entries where $\sum \text{debits} = \sum \text{credits}$ in `long` minor units.
  - **Canonical Account Lock Ordering:** Accounts participating in a multi-leg transaction are locked in deterministic ascending `accountId` order to guarantee deadlock freedom.
- **Hard Invariants:**
  1. No mutable balance updates without corresponding balanced journal entries (`sum(debits) == sum(credits)`).
  2. Idempotent HTTP escrow holds/releases via client-supplied `Idempotency-Key`.
  3. Idempotent Kafka consumption via `processed_events` table committed in the **same local DB transaction** as ledger entries.
  4. Poison-pill / exhausted retry messages route to `.DLT` without stalling healthy partitions, with explicit replay support.
- **Required Edge-Case & Concurrency Tests:**
  - 200-virtual-thread bidirectional settlement test ($A \leftrightarrow B$) with PostgreSQL Testcontainers proving zero deadlocks and zero balance drift.
  - Duplicate `TradeExecutedV1` injection test (deliver same event 5 times $\rightarrow$ exactly 1 journal entry).
  - Poison-pill routing to `.DLT` and successful replay test.

### 4.3 `services/market-data-service`
- **Core DSA:**
  - **In-memory L2 Depth Projection** keyed by `marketSymbol` and price level.
  - **Sequence-Gap Detector** tracking monotonic `sequenceNumber` per `marketSymbol`; triggers automatic snapshot resync when gaps or out-of-order deltas occur.
  - **Fixed-size Circular Ring Buffers** maintaining rolling 1m and 5m OHLCV candles and VWAP without unbounded heap growth.
- **Hard Invariants:**
  1. Completely decoupled CQRS read model (never calls `matching-service` on the hot matching path; only resyncs on sequence gap).
  2. Ring buffers remain bounded in memory regardless of trade volume.
  3. Out-of-order or gapped `OrderBookDeltaV1` messages trigger gap detection and resync rather than silently corrupting L2 depth.
- **Required Edge-Case & Concurrency Tests:**
  - Ring buffer wrap-around and rolling VWAP/OHLCV accuracy unit tests.
  - Dropped/out-of-order delta Testcontainers test proving sequence-gap detection and resync.
  - End-to-end SSE stream test through `api-gateway` verifying `X-Correlation-Id` and live delta push.

---

## 5. Cross-Cutting Non-Negotiables

1. **Database-per-Service:** `matching_db`, `ledger_db`, and `market_data_db` are strictly isolated; no cross-DB queries or shared `@Entity` classes.
2. **Contracts Library Purity:** `libs/platform-contracts` holds ONLY immutable event records (`TradeExecutedV1`, `OrderBookDeltaV1`, `MarketHaltedV1`), `ProblemDetails`, and `TracingHeaders` (enforced by ArchUnit).
3. **End-to-End Traceability:** `X-Correlation-Id` and W3C `traceparent` propagate across both HTTP (`RestClient`, Gateway) and Kafka headers into SLF4J MDC logs (`CorrelationIdMdcFilter`).
4. **Quality & Safety Gates:** Java 25, `@NullMarked` packages (NullAway), ErrorProne, SpotBugs + FindSecBugs, Spotless, ArchUnit, and real PostgreSQL/Kafka Testcontainers (never H2).
5. **Bug Log Discipline:** Every real bug encountered during development must be logged in `docs/bug-log.md` per `.ai/skills/bug-fix-and-log.md`.
6. **Single-Phase Focus:** Build strictly one phase / one service at a time.

---

## 6. Phased Delivery Roadmap

> **Execution Tracker & Sub-Phase Breakdown:** Track active progress and bite-sized sub-phase plans in [`docs/tasks/000-phase-roadmap.md`](./tasks/000-phase-roadmap.md) (workflow rules in [`docs/tasks/README.md`](./tasks/README.md)).

### Phase 0 — Lock North Star, Kafka Infra & Event Contracts
- [x] Lock product spec, architecture alignment, and agent guardrails (`docs/product-spec.md`, `docs/architecture.md`, `AGENTS.md`, `README.md`)
- [x] Add single-node Apache Kafka (KRaft) to `compose.yaml` and provision `matching_db`, `ledger_db`, `market_data_db` in `infra/postgres/init-databases.sql`
- [x] Add immutable versioned event contracts (`TradeExecutedV1`, `OrderBookDeltaV1`, `MarketHaltedV1`) to `libs/platform-contracts` + ArchUnit & serialization unit tests

### Phase 1 — `services/matching-service` (Algorithmic Core)
- [x] Scaffold `services/matching-service` (`:8082`, `matching_db`, Hexagonal `domain/`, `application/`, `adapter/`, ArchUnit suite)
- [ ] Implement pure-Java Limit Order Book (`TreeMap` + intrusive doubly-linked list + `HashMap` index), single-writer per `marketSymbol`, STP, fixed-point `long` math, and ring-buffer volatility circuit breaker
- [ ] Implement append-only WAL + crash recovery, HTTP order/cancel endpoints (`*Api` interfaces), `outbox_events` persistence, and Gateway route `/api/v1/orders/**`
- [ ] Prove invariants via unit tests + Testcontainers WAL crash-recovery & virtual-thread cancel-vs-fill concurrency tests

### Phase 2 — Outbox Relay & `services/settlement-ledger-service` (Financial Core)
- [ ] Implement `FOR UPDATE SKIP LOCKED` Transactional Outbox relay in `matching-service` publishing to Kafka with `X-Correlation-Id` and `traceparent` headers
- [ ] Scaffold `services/settlement-ledger-service` (`:8083`, `ledger_db`, Hexagonal `domain/`, `application/`, `adapter/`, ArchUnit suite)
- [ ] Implement immutable double-entry ledger, canonical account lock ordering, and idempotent HTTP escrow hold/release API (wired from `matching-service` via `RestClient`)
- [ ] Implement idempotent Kafka consumer (`processed_events` in local TX), bounded retries, `.DLT` + replay endpoint, and prove 200-thread deadlock-free settlement, duplicate delivery idempotency, and poison-pill `.DLT` tests

### Phase 3 — `services/market-data-service` (CQRS + Live SSE)
- [ ] Scaffold `services/market-data-service` (`:8084`, `market_data_db`, Vertical Slice `orderbook/`, `candles/`, `stream/`, ArchUnit suite)
- [ ] Implement L2 depth projection, monotonic `sequenceNumber` gap detection + snapshot resync, and circular ring buffers for 1m/5m OHLCV & VWAP
- [ ] Implement HTTP snapshot/candle APIs and live SSE stream routed via `api-gateway` (`/api/v1/markets/**`)
- [ ] Prove sequence-gap resync, ring-buffer accuracy, and end-to-end HTTP + Kafka + SSE correlation/tracing integration tests

### Phase 4 — Chaos Tests, `k6` Load Benchmarks & ADRs
- [ ] Run end-to-end multi-service chaos/recovery test suite across Gateway, Matching, Kafka, Settlement, and Market Data
- [ ] Execute `k6` contention & throughput benchmarks and publish reproducible p50/p95/p99 latency + throughput metrics in `README.md`
- [ ] Finalize core ADRs in `docs/decisions/` (Hexagonal vs Vertical Slice, Single-Writer Order Book & WAL, Double-Entry Ledger & Outbox, CQRS Market Data & Sequence Gaps) and verify `docs/bug-log.md` completeness
