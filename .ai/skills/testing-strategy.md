# Skill: Testing Strategy

Follow this checklist whenever adding or modifying a feature, service, or contract (per `docs/decisions/002-testing-strategy.md`).

## 1. Required Test Layers per Change

1. **Unit Tests (Pure Java — always for logic/helpers):**
   - Test domain logic, edge cases, null/boundary inputs, and `libs/platform-contracts` helpers without booting Spring.
2. **Web / Data Slice Tests (`@WebMvcTest` / `@DataJpaTest`):**
   - `@WebMvcTest`: Test every new or changed controller endpoint for valid payloads, bean-validation `400` errors, `404`/`409` mappings, and RFC 7807 `ProblemDetail` fields (`title`, `status`, `detail`, `errors`, `correlationId`).
   - `@DataJpaTest`: Test custom JPQL/native repository queries and unique/check constraints against PostgreSQL (never H2).
3. **Service Integration Tests (`BaseIntegrationTest` — Black-box HTTP + Real DB):**
   - Verify full request → controller → service → Flyway PostgreSQL round-trip via `RestTestClient`.
   - Assert `X-Correlation-Id` echo and Actuator probe/Prometheus readiness when endpoints or filters change.
   - Update `ApiGatewayRoutingTest` when adding or modifying routes in `services/api-gateway`.
4. **Architecture Tests (`ArchitectureTest`):**
   - Keep `allPackagesMustBeNullMarked`, `common` isolation, `RestTemplate` ban, and controller/service/repository rules green in every module.
5. **Contract & System Tests (Required when services communicate):**
   - **Contract test:** Verify `DomainEvent` JSON serialization/deserialization or downstream `RestClient` DTO expectations whenever a producer/consumer schema changes.
   - **System / E2E smoke test:** Once 2+ domain services interact, verify at least one unstubbed Gateway → Service A → Service B flow.

## 2. Hard Rules
- Never replace PostgreSQL with H2 or disable Flyway in tests.
- Never delete or weaken assertions to make a failing test pass.
- Every bug fix starts with a failing regression test first (see `bug-fix-and-log.md`).
- Run scoped checks while iterating and `.\gradlew.bat spotlessApply check` (with Docker running) before merging to `main`.
