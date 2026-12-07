# Peronella Platform Architecture

> For domain invariants, DSA specifications, and the phased delivery roadmap, see [docs/product-spec.md](./product-spec.md).

## Service Catalog

| Service | Port | Database | Base Route | Internal Architecture | Status |
| --- | --- | --- | --- | --- | --- |
| `api-gateway` | `8080` | None | `/` (routes `/api/v1/**`) | Spring Cloud Gateway MVC (`filter/`) | `ACTIVE` |
| `sample-service` | `8081` | `sample_db` | `/api/v1/sample` | Vertical Slice (`common/`, `health/`) | `ACTIVE` |
| `matching-service` | `8082` | `matching_db` | `/api/v1/orders` | Hexagonal (`domain/`, `application/`, `adapter/`) | `PLANNED` |
| `settlement-ledger-service` | `8083` | `ledger_db` | `/api/v1/ledger` | Hexagonal (`domain/`, `application/`, `adapter/`) | `PLANNED` |
| `market-data-service` | `8084` | `market_data_db` | `/api/v1/markets` | Vertical Slice (`orderbook/`, `candles/`, `stream/`) | `PLANNED` |

## Shared Libraries
- `libs/platform-contracts` (`db.peronella.contracts`): Immutable RFC 7807 `ProblemDetail` helpers (`ProblemDetails`), tracing headers (`TracingHeaders`), `ExchangeTopics`, `OrderSide`, and versioned `DomainEvent` records (`TradeExecutedV1`, `OrderBookDeltaV1`, `MarketHaltedV1`) using fixed-point `long` micro-dollars (`$1.00 = 1_000_000`). Must remain free of JPA, Spring Data, `@Service`, `@Repository`, and web controllers.

## Hybrid Communication Rules (Sync HTTP + Kafka KRaft)

Peronella uses a **hybrid Synchronous HTTP + Asynchronous Event-Driven (Apache Kafka KRaft)** architecture:

1. **Synchronous HTTP (Immediate Control-Plane Responses):**
   - Use Spring `RestClient` (never `RestTemplate`) with configured connect/read timeouts (`spring.http.clients.*`).
   - Reserved strictly for operations requiring an immediate deterministic answer:
     - Gateway -> `matching-service`: order placement and cancellation.
     - `matching-service` -> `settlement-ledger-service`: idempotent escrow fund holds and releases.
     - Gateway -> `market-data-service`: L2 snapshots, rolling candles, and SSE stream subscriptions.
   - Keep payloads DTO-only; never expose JPA `@Entity` classes at HTTP boundaries.

2. **Asynchronous Kafka (KRaft) Events (Decoupled Settlement & Read Fan-Out):**
   - State-mutating services must never emit Kafka messages directly inside request threads without durability guarantees; use a **Transactional Outbox** (`outbox_events` polled with `FOR UPDATE SKIP LOCKED`) committed in the same local DB transaction as domain state / WAL writes.
   - Partition topics by `marketSymbol` so per-market events preserve strict ordering.
   - Consumers must enforce idempotency in the same local database transaction (e.g., `processed_events` table in `ledger_db`) and configure bounded retries with a Dead-Letter Topic (`.DLT`) and replay support.

3. **Database Isolation:**
   - Each stateful service connects exclusively to its own PostgreSQL database (`sample_db`, `matching_db`, `ledger_db`, `market_data_db`) managed by its own Flyway migrations (`V*__*.sql`).
   - Cross-service database queries and shared `@Entity` classes are strictly forbidden.

## Internal Architecture per Service

- **Hexagonal Architecture (`domain/`, `application/`, `adapter/`)** — used by `matching-service` and `settlement-ledger-service` where algorithmic invariants, pure-Java data structures, or financial accounting rules must stay completely isolated from Spring/JPA/Kafka infrastructure.
- **Vertical Slice Architecture (`<feature>/` + `common/`)** — used by `sample-service` and `market-data-service` where feature slices (`orderbook/`, `candles/`, `stream/`) own self-contained read projections, ring buffers, and HTTP/SSE handlers.

## Distributed Tracing & Correlation Standards
- All services include `spring-boot-starter-opentelemetry` and export OTLP traces to `http://localhost:4318/v1/traces` (`otel-lgtm` in `compose.yaml`, Grafana UI on `http://localhost:3000`).
- W3C Trace Context headers (`traceparent`, `tracestate`) and `X-Correlation-Id` (`TracingHeaders.CORRELATION_ID`) must propagate end-to-end across **both HTTP boundaries and Kafka record headers** into SLF4J MDC logs (`CorrelationIdMdcFilter` / consumer interceptors).
- Errors follow RFC 7807 `ProblemDetail` via `ProblemDetails` and service-level `GlobalExceptionHandler`.
