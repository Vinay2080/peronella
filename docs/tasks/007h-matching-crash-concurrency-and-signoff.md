# Sub-Phase 007h: WAL Crash-Recovery & Virtual-Thread Concurrency Tests + Phase 1 Sign-Off

- **Parent Phase:** [Phase 1 Overview](./007-phase1-matching-service.md)
- **Status:** `[ ]` Not Started

## 1. What We Are Building (Proof & Docs Wrap-Up, Zero New Prod Classes)
- `WalCrashRecoveryIntegrationTest.java` (Testcontainers PostgreSQL 18):
  - Submit resting bids/asks, partial sweeps, STP events, and cancels via `MatchingApplicationService` / HTTP.
  - Capture the exact `LimitOrderBook.snapshot()` and `outbox_events` count.
  - Simulate a crash by clearing in-memory state / booting a fresh `MatchingApplicationService` against the same `matching_db` WAL.
  - Verify replayed `LimitOrderBook.snapshot()` matches byte-for-byte **and** `outbox_events` count did not increase (zero duplicate settlement events), and new orders continue cleanly at `marketSeq + 1`.
- `ConcurrentCancelVsFillIntegrationTest.java` (Java 25 Virtual Threads + Testcontainers):
  - Place N resting orders and hammer them concurrently with virtual threads issuing simultaneous market fills and `DELETE` cancels.
  - Prove deterministic single-writer invariant: every order ends either `FILLED` or `CANCELED` (never both), total executed quantity never exceeds original quantity, and `wal_entries` `market_seq` has zero gaps.
- **Docs Update:**
  - Mark `matching-service` as `ACTIVE` in `docs/architecture.md`.
  - Check off Phase 1 checkboxes in `docs/product-spec.md` and `docs/tasks/000-phase-roadmap.md`.
  - Add any encountered bugs to `docs/bug-log.md`.

## 2. Plain-English Explanation & Concepts Taught
This is the **prove-it gate** that separates a toy CRUD app from a production exchange:
- **Crash Replay Determinism:** Proves the WAL actually reconstructs reality without duplicating downstream Kafka work.
- **Cancel-vs-Fill Determinism:** Proves under real multithreaded contention that the single-writer queue prevents double-fills or split-brain states.

## 3. Edge Cases to Think Through
- Does WAL replay handle a halted circuit breaker state (`MarketHaltedV1`) accurately?
- Under 100+ virtual threads racing on the same `orderId`, does every HTTP caller receive a valid deterministic result (`200` fill/cancel or `409 ALREADY_FILLED`/`ALREADY_CANCELED`) with zero `500`s or deadlocks?

## 4. Verification & Sign-Off Gate
- Full monorepo verification: `.\gradlew.bat spotlessApply check`
- **Phase 1 Sign-Off:** Merge `feat/matching-service/phase1-matching-engine` into `main` and plan Phase 2 (`settlement-ledger-service` + Outbox relay) sub-phases.
