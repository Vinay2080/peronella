# Peronella Platform Architecture

## Service Catalog

| Service | Port | Database | Base Route | Owner |
| --- | --- | --- | --- | --- |
| `api-gateway` | `8080` | None | `/` (routes `/api/v1/**`) | Platform Team |
| `sample-service` | `8081` | `sample_db` | `/api/v1/sample` | Platform Team |

## Shared Libraries
- `libs/platform-contracts` (`db.peronella.contracts`): Immutable RFC 7807 `ProblemDetail` helpers, tracing headers, and `DomainEvent` contracts. Must remain free of JPA, Spring Data, `@Service`, `@Repository`, and web controllers.

## Inter-Service Communication Rules
1. **Synchronous HTTP:** Use Spring `RestClient` (never `RestTemplate`). Keep payloads DTO-only, never expose JPA entities.
2. **Asynchronous Events:** Publish immutable Java `record` events implementing `db.peronella.contracts.event.DomainEvent`.
3. **Database Isolation:** Each service connects exclusively to its own PostgreSQL database (`sample_db`, etc.) managed by its own Flyway migrations. Cross-service database queries are strictly forbidden.

## Distributed Tracing & Correlation Standards
- All services include `spring-boot-starter-opentelemetry` and export OTLP traces to `http://localhost:4318/v1/traces` (`otel-lgtm` in `compose.yaml`, Grafana UI on `http://localhost:3000`).
- W3C Trace Context headers (`traceparent`, `tracestate`) and `X-Correlation-Id` (`TracingHeaders.CORRELATION_ID`) are propagated across gateway and service boundaries.
- Errors follow RFC 7807 `ProblemDetail` via `ProblemDetails` and service-level `GlobalExceptionHandler`.
