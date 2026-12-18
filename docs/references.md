# Engineering References & Reading Guide

> Peronella does not follow a single academic paper. It converts a **Continuous Double Auction (CDA) spot exchange** business model into **HLD (microservices + Kafka)** and **LLD/DSA (in-memory order book + ring buffers + double-entry ledger)** using proven exchange and fintech engineering blueprints.

---

## 1. How the Business Model Maps to HLD, LLD & DSA

| Business Concept | HLD Component | LLD & DSA Implementation |
| --- | --- | --- |
| **Order Admission & Escrow Lock** | `api-gateway` -> `matching-service` -> `settlement-ledger-service` (sync HTTP) | Fixed-point `long` micro-dollars (`$1.00 = 1_000_000`); two-phase escrow hold (`holdId`) |
| **Continuous Double Auction (Price-Time Priority)** | Single-writer partitioned executor per `marketSymbol` | Descending/ascending `TreeMap` ($O(\log P)$ best price) + intrusive doubly-linked FIFO `PriceLevelQueue` + `HashMap` ($O(1)$ cancel) |
| **Flash-Crash Protection (LULD)** | `MarketHaltedV1` circuit breaker inside `matching-service` | Fixed-size circular ring buffer sliding-window basis-point check ($O(1)$, zero GC churn) |
| **Crash Recovery Without Double-Settlement** | `matching_db` local TX (`wal_entries` + `outbox_events`) | Command-sourced deterministic replay (`UUID.nameUUIDFromBytes`, supplied `Instant`) |
| **Zero-Sum Settlement** | `settlement-ledger-service` consuming `TradeExecutedV1` | Immutable double-entry journal ($\sum \text{debits} = \sum \text{credits}$) + ascending `accountId` lock order + `processed_events` |
| **Live L2 Depth & Candles** | `market-data-service` (CQRS read model + SSE stream) | Monotonic `sequenceNumber` gap detector + snapshot resync + bounded OHLCV/VWAP ring buffers |

---

## 2. Internal Specs & Architecture Decisions (Start Here)
- **Product North Star:** [`docs/product-spec.md`](./product-spec.md) — Business glossary, domain invariants, DSA choices, and phase roadmap.
- **Service & Messaging Architecture:** [`docs/architecture.md`](./architecture.md) — Sync HTTP vs. async Kafka rules, Hexagonal vs. Vertical Slice boundaries, and tracing standards.
- **Matching Engine ADR:** [`docs/decisions/005-phase1-matching-engine-architecture.md`](./decisions/005-phase1-matching-engine-architecture.md) — Why `matching-service` uses a single-writer executor, pure-Java `domain/`, WAL + Outbox, STP, and a ring-buffer circuit breaker.
- **All ADRs:** [`docs/decisions/`](./decisions/) (`001` Monorepo/DB-per-Service, `002` Testing Strategy, `003` Gradle & Static Gates, `004` Kafka KRaft & Event Contracts, `005` Matching Engine).
- **Domain Glossary & Visual Guide:** [`docs/glossary/`](./glossary/README.md) · [`docs/guides/phase1-matching-workflows.html`](./guides/phase1-matching-workflows.html).

---

## 3. Industry Case Studies (Exchange & Ledger Equivalents to Google/Netflix Docs)

| Case Study / Source | What It Teaches (Business -> HLD/LLD) | Link |
| --- | --- | --- |
| **Martin Fowler — *The LMAX Architecture*** | Landmark real-world financial exchange case study: single-writer business logic per book (zero locks), mechanical sympathy, pre-allocated ring buffers, and event-log replay. | [martinfowler.com/articles/lmax.html](https://martinfowler.com/articles/lmax.html) |
| **WK Selph — *How to Build a Fast Limit Order Book* (QuantCup / `howtohft`)** | The canonical LLD/DSA blueprint for matching engines: price ladder + intrusive doubly-linked FIFO queues + `HashMap` order index for $O(1)$ cancel/fill. | [github.com/ajtulloch/quantcup-orderbook](https://github.com/ajtulloch/quantcup-orderbook) |
| **Stripe Engineering — *Ledger: Tracking and Validating Money Movement*** | How payment business models map to immutable fund-flow state machines and automated mathematical completeness checks. | [stripe.dev/blog/ledger-stripe-system-for-tracking-and-validating-money-movement](https://stripe.dev/blog/ledger-stripe-system-for-tracking-and-validating-money-movement) |
| **TigerBeetle Docs — *Double-Entry Accounting Architecture*** | Why in-place `UPDATE balance` corrupts data at scale, two-phase pending/post/void escrow holds, and splitting financial OLTP from metadata OLGP. | [docs.tigerbeetle.com](https://docs.tigerbeetle.com/) |
| **Jane Street, Coinbase, Kraken & Uber Engineering** | Industry talks/blogs: *"How to Build an Exchange"* (Jane Street), deterministic STP inside the matching loop (Coinbase), Rust/C++ matching isolation (Kraken), and append-only `LedgerStore` (Uber). | *(Search titles by company engineering blog / YouTube)* |
| **AWS EC2 — *Attribute-Based Instance Type Selection (Spot Fleet)*** | How cloud markets handle multi-spec hardware without breaking standardized SKUs: map buyer `InstanceRequirements` (vCPU, memory, CPU vendor) down to matching concrete instance types via a pre-allocation resolver. | [docs.aws.amazon.com/.../ec2-fleet-attribute-based-instance-type-selection.html](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/ec2-fleet-attribute-based-instance-type-selection.html) · [API_InstanceRequirements](https://docs.aws.amazon.com/AWSEC2/latest/APIReference/API_InstanceRequirements.html) |
| **SF Compute & Commodity Exchanges — *Compute Contract Standardization*** | Why physical GPU clusters (InfiniBand vs. PCIe, region, SLA) require strict contract grades to achieve fungibility—mirroring how power markets (PJM/ERCOT) and CME futures standardize underlying assets before matching. | *(Search SF Compute Spot / CME contract specs)* |

### Core Books Covering the Full Stack
1. **HLD & LLD of Exchanges:** Alex Xu & Sahn Lam — *System Design Interview: An Insider's Guide, Vol. 2* (**"Stock Exchange"** chapter: Gateway → Risk/Wallet → Sequencer → Matching Engine → Order Book → Market Data → Ledger).
2. **Distributed Data & Reliability:** Martin Kleppmann — *Designing Data-Intensive Applications* (WAL, single-writer logs, idempotency, derived CQRS streams).
3. **Business Model → Code Translation:** Eric Evans — *Domain-Driven Design* (Ubiquitous Language, Aggregates, Domain Events, Hexagonal boundaries).

---

## 4. Architecture, Data Isolation & Event Patterns

| Pattern / Spec | Core Idea Used in Peronella | Link |
| --- | --- | --- |
| **Alistair Cockburn — *Hexagonal Architecture*** | Isolating `domain/` and `application/` ports from Spring MVC, JPA, and Kafka `adapter/`s (`matching-service`, `settlement-ledger-service`). | [alistair.cockburn.us/hexagonal-architecture/](https://alistair.cockburn.us/hexagonal-architecture/) |
| **Chris Richardson — *Database per Service*** | Strict schema isolation across `matching_db`, `ledger_db`, and `market_data_db` with zero cross-DB joins or shared entities. | [microservices.io/patterns/data/database-per-service.html](https://microservices.io/patterns/data/database-per-service.html) |
| **Chris Richardson — *Transactional Outbox*** | Writing `outbox_events` in the same local PostgreSQL transaction as `wal_entries` / ledger entries to eliminate dual-write data loss. | [microservices.io/patterns/data/transactional-outbox.html](https://microservices.io/patterns/data/transactional-outbox.html) |
| **PostgreSQL Docs — *`SELECT ... FOR UPDATE SKIP LOCKED`*** | Lock-free concurrent outbox polling across relay workers without head-of-line blocking (Phase 2). | [postgresql.org/docs/current/sql-select.html](https://www.postgresql.org/docs/current/sql-select.html) |
| **Martin Fowler — *CQRS* & *Event Sourcing*** | Separating matching writes from `market-data-service` L2/candle projections, and replaying `wal_entries` deterministically on crash. | [CQRS](https://martinfowler.com/bliki/CQRS.html) · [Event Sourcing](https://martinfowler.com/eaaDev/EventSourcing.html) |

---

## 5. HTTP Error & Distributed Tracing Standards

| Standard | Core Idea Used in Peronella | Link |
| --- | --- | --- |
| **IETF RFC 9457 (obsoletes RFC 7807) — *Problem Details for HTTP APIs*** | Machine-readable `application/problem+json` error payloads (`ProblemDetails` + `GlobalExceptionHandler`). | [datatracker.ietf.org/doc/html/rfc9457](https://datatracker.ietf.org/doc/html/rfc9457) · [rfc7807](https://datatracker.ietf.org/doc/html/rfc7807) |
| **W3C Recommendation — *Trace Context*** | Standard `traceparent` and `tracestate` headers propagated end-to-end across `api-gateway`, `RestClient`, and Kafka headers. | [w3.org/TR/trace-context/](https://www.w3.org/TR/trace-context/) |

---

## 6. Recommended Reading Order Right Now (Post-`007c`)
1. **15 min (HLD + Concurrency):** Read *The LMAX Architecture* ([martinfowler.com/articles/lmax.html](https://martinfowler.com/articles/lmax.html)).
2. **20 min (Business → HLD/LLD):** Read the *"Stock Exchange"* chapter in *System Design Interview Vol. 2* (ByteByteGo) alongside [`docs/product-spec.md`](./product-spec.md).
3. **10 min (Phase 1 Decisions):** Read [`docs/decisions/005-phase1-matching-engine-architecture.md`](./decisions/005-phase1-matching-engine-architecture.md).
4. **15 min (Before Phase 2 Ledger):** Read Stripe's *Ledger* post and TigerBeetle's *Double-Entry Accounting* docs.
