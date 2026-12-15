# Task: Phase 0 — Local Kafka (KRaft) Infra, Isolated DBs & Shared Event Contracts

## Goal
Establish the Phase 0 messaging and persistence foundation for the Spot GPU Compute Exchange: local single-node Apache Kafka (KRaft) + Kafka UI, isolated PostgreSQL databases (`matching_db`, `ledger_db`, `market_data_db`), and immutable versioned `DomainEvent` records in `libs/platform-contracts`.

## Locked Design Decisions (Developer-Approved)
1. **Kafka Broker & UI (`compose.yaml`):** Official `apache/kafka` in KRaft single-node mode (no Zookeeper) + `ghcr.io/kafbat/kafka-ui` (`:8085`) for visual topic, partition, and `.DLT` inspection.
2. **Fixed-Point Monetary Scale:** Micro-dollars (`long priceMicros`, `$1.00 = 1_000_000` / $10^{-6}$ USD) across all contracts and services for exact sub-cent GPU tick arithmetic without `float`/`double` or `BigDecimal` GC overhead.
3. **Event Wire Format (`libs/platform-contracts`):** Flat immutable Java `record`s implementing `DomainEvent` serialized as JSON, with `X-Correlation-Id` and W3C `traceparent` propagated via Kafka record headers.
4. **Order Book Delta Granularity (`OrderBookDeltaV1`):** Aggregated L2 price-level deltas (`side`, `priceMicros`, `newTotalQuantityAtLevel`, where `0` removes the level) so public market data stays compact, idempotent per sequence number, and never leaks private `orderId`s.

## Affected Services & Contract Impact
- **Affected Modules:** `compose.yaml`, `infra/postgres/init-databases.sql`, `libs/platform-contracts`, `docs/product-spec.md`, `docs/architecture.md`, `README.md`
- **API / Route Changes:** None.
- **Contract / Event Impact:** Additive additions to `libs/platform-contracts` (`ExchangeTopics`, `OrderSide`, `TradeExecutedV1`, `OrderBookDeltaV1`, `MarketHaltedV1`); existing `ProblemDetails`, `TracingHeaders`, and `DomainEvent` remain untouched and backward-compatible.
- **Database / Flyway Impact:** Adds `matching_db`, `ledger_db`, and `market_data_db` to `infra/postgres/init-databases.sql` (Flyway schemas will be owned and added individually by each service in Phases 1–3).

## Implementation Plan
1. **PostgreSQL Isolated Databases (`infra/postgres/init-databases.sql`):**
   - Keep `sample_db` and add `matching_db`, `ledger_db`, and `market_data_db` with `GRANT ALL PRIVILEGES` to `peronella`.
2. **Local Kafka KRaft + Kafka UI (`compose.yaml`):**
   - Add `kafka` service (`apache/kafka` KRaft single-node, host port `9092`, internal listener `kafka:29092`, health check, persistent volume).
   - Add `kafka-init` one-shot service pre-creating `exchange.trades.v1`, `exchange.trades.v1.DLT`, `exchange.orderbook-deltas.v1`, and `exchange.market-events.v1` (3 partitions each).
   - Add `kafka-ui` (`ghcr.io/kafbat/kafka-ui`, port `8085:8080`) wired to `kafka:29092`.
3. **Immutable Event Contracts (`libs/platform-contracts/src/main/java/db/peronella/contracts/event/`):**
   - `ExchangeTopics`: Topic name constants (`TRADES_V1`, `TRADES_V1_DLT`, `ORDERBOOK_DELTAS_V1`, `MARKET_EVENTS_V1`).
   - `OrderSide`: Enum (`BID`, `ASK`).
   - `TradeExecutedV1` (`DomainEvent`): `eventId`, `occurredAt`, `tradeId`, `marketSymbol`, `sequenceNumber`, `makerOrderId`, `takerOrderId`, `makerAccountId`, `takerAccountId`, `takerSide`, `holdId`, `priceMicros`, `quantity`, `totalNotionalMicros` — compact constructor validates positive values, non-blank `marketSymbol`, `sequenceNumber >= 1`, `takerSide` non-null, and `Math.multiplyExact(priceMicros, quantity) == totalNotionalMicros`.
   - `OrderBookDeltaV1` (`DomainEvent`): `eventId`, `occurredAt`, `marketSymbol`, `sequenceNumber`, `side`, `priceMicros`, `newTotalQuantityAtLevel` (`>= 0`).
   - `MarketHaltedV1` (`DomainEvent`): `eventId`, `occurredAt`, `marketSymbol`, `sequenceNumber`, `reason`, `haltDurationMillis` (`> 0`).
4. **Tests & Docs:**
   - Add unit tests in `libs/platform-contracts/src/test/java/db/peronella/contracts/event/` covering compact-constructor invariant checks, overflow guards, and JSON serialization round-trips.
   - Verify `PlatformContractsArchitectureTest` passes (`@NullMarked`, pure Java).
   - Check off Phase 0 items in `docs/product-spec.md` and note local Kafka/Kafka-UI ports in `docs/architecture.md` and `README.md`.

## Verification Plan
- Scoped verification: `.\gradlew.bat :libs:platform-contracts:spotlessApply :libs:platform-contracts:check`
- Full monorepo verification (including Docker `compose.yaml` validation + all services): `docker compose config -q` and `.\gradlew.bat spotlessApply check`
