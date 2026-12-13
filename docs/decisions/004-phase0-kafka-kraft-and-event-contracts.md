# ADR-004: Phase 0 — Local Kafka KRaft Infrastructure & Fixed-Point Event Contracts

- **Status:** Accepted
- **Date:** 2026-12-07

## Context
Peronella's Spot GPU Compute Exchange separates synchronous control-plane operations (order admission, escrow reservation, cancellation, market-data reads) from asynchronous event-driven settlement and market-data projection (`docs/product-spec.md`). Before building `matching-service` (Phase 1), `settlement-ledger-service` (Phase 2), or `market-data-service` (Phase 3), we needed:
1. Local Kafka broker infrastructure without Zookeeper operational overhead.
2. Isolated PostgreSQL databases per domain service in `infra/postgres/init-databases.sql`.
3. Pure, immutable cross-service event schemas in `libs/platform-contracts` with exact financial arithmetic.

## Options Considered & Decisions
1. **Kafka Broker & Developer Visibility (`compose.yaml`):**
   - **Chosen:** Official `apache/kafka` in KRaft single-node mode (`localhost:9092`, internal `kafka:29092`), paired with a `kafka-init` one-shot container pre-creating `exchange.trades.v1`, `exchange.trades.v1.DLT`, `exchange.orderbook-deltas.v1`, and `exchange.market-events.v1` (3 partitions each), plus `ghcr.io/kafbat/kafka-ui` (`:8085`).
   - *Rejected:* Zookeeper-based Confluent images (heavier local footprint and deprecated Kafka mode).
2. **Monetary Scale & Arithmetic:**
   - **Chosen:** Fixed-point micro-dollars (`long priceMicros`, `$1.00 = 1_000_000` / $10^{-6}$ USD) verified via `Math.multiplyExact`/`Math.addExact`/`Math.subtractExact`.
   - *Rejected:* `float`/`double` (IEEE-754 rounding drift) and `BigDecimal` in hot matching loops (heap allocation / GC churn).
3. **Event Wire Format & Privacy (`OrderBookDeltaV1`):**
   - **Chosen:** Flat immutable Java `record`s (`TradeExecutedV1`, `OrderBookDeltaV1`, `MarketHaltedV1`) implementing `DomainEvent` in `libs/platform-contracts`, with compact constructor invariant validation (`marketSymbol` non-blank, `sequenceNumber >= 1`, `makerOrderId != takerOrderId`, `makerAccountId != takerAccountId`, exact notional). `OrderBookDeltaV1` emits aggregated L2 price-level totals (`newTotalQuantityAtLevel`, where `0` removes the level).
   - *Rejected:* Exposing per-order L3 events (`orderId`) on public market-data topics (leaks trader order sizes/identities and bloats read-model projections).

## Consequences & Pitfalls
- **Postgres Volume Initialization Pitfall:** Docker Postgres only executes `infra/postgres/init-databases.sql` on an uninitialized data volume. Existing local containers upgraded across phases require `docker compose down -v && docker compose up -d` once so `matching_db`, `ledger_db`, and `market_data_db` exist before running services directly outside Testcontainers.
- Any modification to `libs/platform-contracts` requires running full monorepo verification (`.\gradlew.bat spotlessApply check`) across all downstream modules (`contract-change.md`).
