# Peronella — Intraday Electricity Exchange & Settlement Engine

Peronella is a hybrid Microservices + Event-Driven continuous double-auction exchange for intraday wholesale electricity contracts (e.g., `PWR-BASE-ERCOT-1H`, whole `MWh`).
It combines an in-memory single-writer Limit Order Book with deterministic WAL crash recovery, an immutable double-entry settlement ledger over Kafka, and a CQRS market-data projection with live SSE streaming.
Built on strict DB-per-service isolation, compile-time null/static safety, ArchUnit enforcement, and end-to-end distributed tracing.

## Stack
- **Language & Frameworks:** Java 25 (LTS), Spring Boot `4.2.0`, Spring Cloud `2026.0.0` (Gateway Web MVC)
- **Build & Quality:** Gradle Kotlin DSL (`build-logic/` + `libs.versions.toml`), Spotless, ErrorProne + NullAway (JSpecify), SpotBugs + FindSecBugs, ArchUnit
- **Data, Messaging & Observability:** PostgreSQL 18 + Flyway, Apache Kafka (KRaft `:9092`, Kafka UI `:8085`), OpenTelemetry LGTM (`localhost:3000`), Testcontainers

## Documentation Map
- **North Star & Roadmap:** [`docs/product-spec.md`](./docs/product-spec.md)
- **System & Service Architecture:** [`docs/architecture.md`](./docs/architecture.md)
- **Architecture Decision Records:** [`docs/decisions/`](./docs/decisions/)
- **External References & Reading Guide:** [`docs/references.md`](./docs/references.md)
- **Post-Phase-4 Backlog:** [`docs/backlog.md`](./docs/backlog.md)
- **Engineering Bug Log:** [`docs/bug-log.md`](./docs/bug-log.md)

## Quickstart
1. Enable shared Git hooks (once per clone — blocks direct commits to `main` and runs `spotlessCheck`):
   ```powershell
   git config core.hooksPath .githooks
   ```
2. Start local infrastructure (PostgreSQL 18, Kafka KRaft + UI, Grafana OTel LGTM):
   ```powershell
   docker compose up -d
   ```
3. Run currently active services:
   ```powershell
   .\gradlew.bat :services:sample-service:bootRun
   .\gradlew.bat :services:api-gateway:bootRun
   ```
4. Verify full monorepo (formatting, static analysis, ArchUnit, unit & Testcontainers integration tests):
   ```powershell
   .\gradlew.bat spotlessApply check
   ```
   On macOS/Linux: `./gradlew spotlessApply check` (CI non-mutating: `./gradlew check`).
