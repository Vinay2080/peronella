# Engineering References & Reading Guide

> Peronella does not follow a single academic paper. It combines battle-tested exchange engineering blueprints, microservices reliability patterns, and open web standards—all locked into Peronella's own specs and ADRs.

---

## 1. Internal Specs & Architecture Decisions (Start Here)
- **Product North Star:** [`docs/product-spec.md`](./product-spec.md) — Domain glossary, service boundaries, invariants, and phase roadmap.
- **Service & Messaging Architecture:** [`docs/architecture.md`](./architecture.md) — Sync HTTP vs. async Kafka rules, Hexagonal vs. Vertical Slice boundaries, and tracing standards.
- **Matching Engine ADR:** [`docs/decisions/005-phase1-matching-engine-architecture.md`](./decisions/005-phase1-matching-engine-architecture.md) — Why `matching-service` uses a single-writer executor, pure-Java `domain/`, WAL + Outbox, STP, and a ring-buffer circuit breaker.
- **All ADRs:** [`docs/decisions/`](./decisions/) (`001` Monorepo/DB-per-Service, `002` Testing Strategy, `003` Gradle & Static Gates, `004` Kafka KRaft & Event Contracts, `005` Matching Engine).
- **Domain Glossary & Visual Guide:** [`docs/glossary/`](./glossary/README.md) · [`docs/guides/phase1-matching-workflows.html`](./guides/phase1-matching-workflows.html).

---

## 2. Matching Engine & Single-Writer Concurrency (Phase 1)

| Reference | Core Idea Used in Peronella | Link |
| --- | --- | --- |
| **Martin Fowler — *The LMAX Architecture*** | Single-writer per-partition execution (zero lock contention on the hot matching path), mechanical sympathy, pre-allocated ring buffers, and command/event replay. | [martinfowler.com/articles/lmax.html](https://martinfowler.com/articles/lmax.html) |
| **WK Selph — *How to Build a Fast Limit Order Book* (QuantCup / `howtohft`)** | Hybrid order book layout: sorted price ladder + intrusive doubly-linked FIFO queue (`PriceLevelQueue` / `OrderNode`) + `HashMap` order index for $O(1)$ cancel/fill. | [github.com/ajtulloch/quantcup-orderbook](https://github.com/ajtulloch/quantcup-orderbook) *(canonical QuantCup C++ reference)* |

---

## 3. Architecture, Data Isolation & Event Patterns (Phases 0–3)

| Reference | Core Idea Used in Peronella | Link |
| --- | --- | --- |
| **Alistair Cockburn — *Hexagonal Architecture (Ports and Adapters)*** | Isolating `domain/` and `application/` ports from Spring MVC, JPA, and Kafka `adapter/`s (`matching-service`, `settlement-ledger-service`). | [alistair.cockburn.us/hexagonal-architecture/](https://alistair.cockburn.us/hexagonal-architecture/) |
| **Chris Richardson — *Database per Service*** | Strict schema isolation across `matching_db`, `ledger_db`, and `market_data_db` with zero cross-DB joins or shared entities. | [microservices.io/patterns/data/database-per-service.html](https://microservices.io/patterns/data/database-per-service.html) |
| **Chris Richardson — *Transactional Outbox*** | Writing `outbox_events` in the same local PostgreSQL transaction as `wal_entries` / ledger entries to eliminate dual-write data loss. | [microservices.io/patterns/data/transactional-outbox.html](https://microservices.io/patterns/data/transactional-outbox.html) |
| **PostgreSQL Docs — *`SELECT ... FOR UPDATE SKIP LOCKED`*** | Lock-free concurrent outbox polling across relay workers without head-of-line blocking (Phase 2). | [postgresql.org/docs/current/sql-select.html](https://www.postgresql.org/docs/current/sql-select.html) |
| **Martin Fowler — *CQRS*** | Separating the write/matching command model (`matching-service`) from the read-optimized L2 depth & candle projections (`market-data-service`, Phase 3). | [martinfowler.com/bliki/CQRS.html](https://martinfowler.com/bliki/CQRS.html) |
| **Martin Fowler — *Event Sourcing*** | Reconstructing exact in-memory `LimitOrderBook` state deterministically by replaying `wal_entries` in `market_seq` order after a crash. | [martinfowler.com/eaaDev/EventSourcing.html](https://martinfowler.com/eaaDev/EventSourcing.html) |

---

## 4. HTTP Error & Distributed Tracing Standards (All Services)

| Standard | Core Idea Used in Peronella | Link |
| --- | --- | --- |
| **IETF RFC 9457 (obsoletes RFC 7807) — *Problem Details for HTTP APIs*** | Machine-readable `application/problem+json` error payloads (`ProblemDetails` + `GlobalExceptionHandler`). | [datatracker.ietf.org/doc/html/rfc9457](https://datatracker.ietf.org/doc/html/rfc9457) · [rfc7807](https://datatracker.ietf.org/doc/html/rfc7807) |
| **W3C Recommendation — *Trace Context*** | Standard `traceparent` and `tracestate` headers propagated end-to-end across `api-gateway`, `RestClient`, and Kafka headers. | [w3.org/TR/trace-context/](https://www.w3.org/TR/trace-context/) |

---

## 5. Recommended Reading Order Right Now (Post-`007c`)
1. **15 min:** Skim *The LMAX Architecture* (why `LimitOrderBook` runs single-threaded per market without locks).
2. **10 min:** Read `docs/decisions/005-phase1-matching-engine-architecture.md` (how Peronella adapts LMAX + Hexagonal + WAL).
3. **10 min:** Skim *Transactional Outbox* and *CQRS* before Phases 2–3.
