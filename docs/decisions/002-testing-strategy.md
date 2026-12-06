# ADR-002: Microservices Testing Strategy

- **Status:** Accepted
- **Date:** 2026-12-06

## Context
As the Peronella platform grows from starter services (`api-gateway`, `sample-service`) into domain microservices, both human developers and AI agents need an explicit, non-negotiable testing standard covering white-box internals, black-box HTTP/DB contracts, and structural rules without slow or flaky mocks.

## Decision
Every service and shared library follows a five-layer testing strategy enforced via `.ai/skills/testing-strategy.md`:

1. **Unit Tests (White-box, no Spring context):**
   - Test pure domain rules, mappers, validators, and `libs/platform-contracts` helpers directly with JUnit 6 + AssertJ.
2. **Slice Tests (`@WebMvcTest`, `@DataJpaTest`):**
   - Test HTTP request validation, JSON serialization, status codes, and RFC 7807 `ProblemDetail` error paths via `@WebMvcTest`.
   - Test custom `@Repository` queries and entity constraints via `@DataJpaTest` backed by PostgreSQL Testcontainers (never H2 in-memory substitution).
3. **Service Integration Tests (Black-box HTTP + Real Infrastructure):**
   - Every stateful service extends `BaseIntegrationTest` (`@SpringBootTest(RANDOM_PORT)` + `@ServiceConnection` PostgreSQL 18 + Flyway).
   - Verify end-to-end persistence, migrations, Actuator probes (`/actuator/health/liveness`, `/actuator/health/readiness`), `/actuator/prometheus` (`@AutoConfigureMetrics`), and `X-Correlation-Id` / `traceparent` propagation.
   - `api-gateway` tests verify route forwarding and header propagation against HTTP stubs (`ApiGatewayRoutingTest`).
4. **Architecture & Static Gates (ArchUnit + Compile/Bytecode):**
   - Every module maintains an `ArchitectureTest` enforcing `@NullMarked` packages, layer isolation, constructor injection, and no `RestTemplate`/`@Entity` leaks.
5. **Cross-Service Contract & System E2E Tests (Triggered on Service-to-Service Calls):**
   - When one service consumes another service's REST API or `DomainEvent`, add consumer/producer schema or JSON backward-compatibility tests.
   - When two or more domain services interact in business flows, add a multi-service end-to-end smoke suite without stubs.

## Consequences
- **No H2 database mocks:** PostgreSQL syntax, Flyway SQL, and constraints are verified identically to production (`postgres:18-trixie`).
- **Docker requirement:** Running full integration checks requires a running Docker daemon locally and in CI (`ubuntu-latest`).
- **Repeatable AI behavior:** New services and features automatically include both happy-path and RFC 7807 failure-path coverage before merging to `main`.
