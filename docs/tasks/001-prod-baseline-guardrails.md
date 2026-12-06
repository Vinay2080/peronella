# Task: Production Baseline Guardrails (Phase 1)

## Goal
Add compile-time null/bug safety, bytecode security analysis, production health/metrics/logging/timeout defaults, and stricter architecture rules across the monorepo without changing public API contracts or database schemas.

## Affected Services & Contract Impact
- **Affected Modules:** `build.gradle.kts` (root), `libs/platform-contracts`, `services/api-gateway`, `services/sample-service`
- **API / Route Changes:** None for business endpoints; exposes `/actuator/health/liveness`, `/actuator/health/readiness`, `/actuator/metrics`, and `/actuator/prometheus`.
- **Contract / Event Impact:** Additive JSpecify nullability annotations (`@NullMarked`, `@Nullable`) on `libs/platform-contracts`; no DTO schema or `DomainEvent` breaking changes.
- **Database / Flyway Impact:** None (HikariCP pool/connection timeout config only).

## Implementation Plan
1. Configure Error Prone (`2.53.0`), NullAway (`0.14.4` with JSpecify `onlyNullMarked = true` and `jspecifyMode = true`), and SpotBugs (`6.5.15`) + FindSecBugs (`1.14.0`) with `config/spotbugs/spotbugs-exclude.xml` in root `build.gradle.kts`.
2. Add JSpecify `@NullMarked` `package-info.java` to all main packages in `libs/platform-contracts`, `services/api-gateway`, and `services/sample-service`, plus explicit `@Nullable` annotations where null is valid.
3. Add `CorrelationIdMdcFilter` to `services/sample-service` so `X-Correlation-Id` is populated in SLF4J MDC and echoed on responses, matching `services/api-gateway`.
4. Add `micrometer-registry-prometheus`, Kubernetes probes (`liveness`/`readiness`), `server.shutdown: graceful`, `logging.structured.format.console: ecs`, HTTP client timeouts (`spring.http.clients.*`), and HikariCP timeouts to service `application.yaml` files.
5. Expand ArchUnit suites across all 3 modules (enforce `@NullMarked` on main packages, no `RestTemplate`, no `System.out`/`JUL`, `common` package isolation, service/repository placement) and add probe/metrics/correlation integration tests.

## Verification Plan
- Scoped tests: `.\gradlew.bat :libs:platform-contracts:check :services:api-gateway:check :services:sample-service:check`
- Full monorepo check: `.\gradlew.bat spotlessApply check`
