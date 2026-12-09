# Sub-Phase 007e: Postgres WAL & Outbox Flyway Schema, Entities & Adapter

- **Parent Phase:** [Phase 1 Overview](./007-phase1-matching-service.md)
- **Status:** `[ ]` Not Started

## 1. What We Are Building (Ports + Persistence Adapter, 4 Main Classes + 1 Migration)
- `services/matching-service/src/main/resources/db/migration/V2__wal_and_outbox.sql` (`wal_entries` + `outbox_events` with partial index on `status = 'PENDING'`)
- `application/port/out/WalPort.java` & `application/port/out/OutboxPort.java` (pure Java Hexagonal ports + immutable command/record inputs)
- `adapter/out/persistence/WalEntryEntity.java` & `OutboxEventEntity.java` (JPA entities — isolated strictly inside `adapter/out/persistence/`)
- `adapter/out/persistence/WalEntryRepository.java`, `OutboxEventRepository.java` & `PostgresWalAndOutboxAdapter.java`
- **Slice Test:** `PostgresWalAndOutboxAdapterTest.java` (`@DataJpaTest` against real PostgreSQL Testcontainers — never H2)

## 2. Plain-English Explanation & Concepts Taught
- **Command-Sourced WAL (`wal_entries`):** Stores every deterministic command (`market_symbol`, `market_seq`, `command_type`, `order_id`, `account_id`, `side`, `order_type`, `stp_mode`, `price_micros`, `quantity`, `hold_id`, `occurred_at`) with a unique constraint on `(market_symbol, market_seq)` so sequence ordering can never fork.
- **Transactional Outbox (`outbox_events`):** Stores serialized JSON (`TradeExecutedV1`, `OrderBookDeltaV1`, `MarketHaltedV1`) plus `correlation_id` and `traceparent` in the **same DB transaction** as `wal_entries`, with a partial index (`WHERE status = 'PENDING'`) ready for Phase 2's `FOR UPDATE SKIP LOCKED` relay.

## 3. Edge Cases to Think Through
- Duplicate `(market_symbol, market_seq)` insert fails cleanly with a unique constraint violation.
- Replay query returns `wal_entries` strictly ordered by `market_seq ASC` per market.
- `outbox_events` preserves `X-Correlation-Id` and W3C `traceparent` (nullable when absent) and handles Jackson 3 (`tools.jackson`) `Instant` ISO-8601 serialization cleanly.
- ArchUnit confirms neither `domain/` nor `application/` imports JPA `@Entity` or Spring Data repositories.

## 4. Verification & Sign-Off Gate
- Run: `.\gradlew.bat :services:matching-service:spotlessApply :services:matching-service:check`
- **Review Gate:** Inspect `V2__wal_and_outbox.sql` schema and `@DataJpaTest` output before moving to [`007f`](./007f-matching-application-and-escrow-port.md).
