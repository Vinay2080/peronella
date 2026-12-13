# ADR-005: Phase 1 — `matching-service` Hexagonal Engine, Single-Writer Concurrency, WAL & Circuit Breaker

- **Status:** Accepted
- **Date:** 2026-12-08

## Context
`services/matching-service` (`:8082`, `matching_db`) is the core continuous double-auction order book engine for spot GPU-hour contracts. It must sustain strict price-time priority ($O(\log P)$ price lookup + $O(1)$ FIFO append/cancel), prevent self-trading, enforce pre-trade buyer escrow holds, recover deterministically after process crashes without re-emitting settled trades, protect markets against flash volatility spikes, and resolve concurrent cancel-vs-fill races without deadlocks or corrupt pointers.

## Options Considered & Locked Decisions
1. **Internal Architecture (Hexagonal `domain/`, `application/`, `adapter/`):**
   - **Chosen:** Pure-Java `domain/` (`TreeMap<Long, PriceLevelQueue>` + intrusive `OrderNode` + `HashMap<UUID, OrderNode>` + `VolatilityCircuitBreaker`) with zero Spring/JPA/Jackson dependencies, enforced by `ArchitectureTest`.
   - *Rejected:* Package-by-feature mixing JPA `@Entity` or Spring `@Service` annotations directly inside matching structures (couples algorithmic invariants to persistence/framework lifecycles).
2. **Concurrency Model (Cancel-vs-Fill Ordering):**
   - **Chosen:** Partitioned single-writer `ExecutorService` per `marketSymbol` (`MarketPartitionExecutor` using `ConcurrentHashMap<String, ExecutorService>` + `CompletableFuture`), isolating state transitions within each market while allowing parallel execution across independent markets.
   - *Rejected:* Global coarse locking (blocks all markets), or fine-grained per-level locks (high deadlock risk across multi-level sweeps and cancel races).
3. **Crash Recovery & Event Durability:**
   - **Chosen:** Command-sourced `wal_entries` + transactional `outbox_events` committed in one local PostgreSQL transaction (`matching_db`) **before** returning the HTTP response; persistence failures reload the market's book state from WAL; process startup deterministically replays `wal_entries`.
   - *Rejected:* Direct Kafka publishing inside request threads (dual-write loss) or unpersisted in-memory state.
4. **Self-Trade Prevention (STP):**
   - **Chosen:** Default `StpMode.CANCEL_TAKER`, with optional per-order `CANCEL_MAKER` and `CANCEL_BOTH`.
5. **Volatility Circuit Breaker:**
   - **Chosen:** Fixed-size circular ring buffer per `marketSymbol` checking sliding-window price movement in basis points; trips `MarketHaltedV1`, rejects orders (`409`/`503` `ProblemDetail`) until `haltedUntil`, and auto-resumes.
6. **Phase 1 Escrow Boundary (`EscrowPort`):**
   - **Chosen:** Hexagonal `EscrowPort` defined in `application/` backed by a deterministic local stub adapter in Phase 1, cleanly swappable to synchronous Spring `RestClient` -> `settlement-ledger-service:8083` in Phase 2.

## Consequences
- Every Phase 1 invariant must be proven progressively across sub-phases [`007a`–`007h`](../tasks/007-phase1-matching-service.md), culminating in Postgres Testcontainers WAL replay verification and virtual-thread concurrent cancel-vs-fill stress tests in `007h`.
- Minor sub-phase implementation choices (visibility boundaries, exact exception types, pointer cleanup invariants) are documented alongside each sub-phase file (`007a`, `007b`, ...).
