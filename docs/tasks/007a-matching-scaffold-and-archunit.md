# Sub-Phase 007a: Module Scaffold, Config & Hexagonal ArchUnit Gate

- **Parent Phase:** [Phase 1 Overview](./007-phase1-matching-service.md)
- **Status:** `[x]` Complete — Verified (`spotlessApply` + `check`)

## 1. What We Are Building
- **Config / Build:**
  - `settings.gradle.kts` (include `"services:matching-service"`)
  - `services/matching-service/build.gradle.kts` (`peronella.spring-boot-service` + JPA, Flyway, Postgres, Validation, Actuator, OTel, Prometheus, SpringDoc, Testcontainers, ArchUnit)
  - `services/matching-service/src/main/resources/application.yaml` (port `8082`, `matching_db`, `open-in-view: false`, `ddl-auto: validate`, `fail_on_pagination_over_collection_fetch: true`, virtual threads, graceful shutdown, ECS console logs)
  - `services/matching-service/src/main/resources/db/migration/V1__init.sql` (baseline placeholder)
  - `services/matching-service/AGENTS.md`
- **Java Classes (2 main + `@NullMarked` package markers + 3 test classes):**
  - `db.peronella.matching.MatchingServiceApplication`
  - `package-info.java` (`@NullMarked`) for `db.peronella.matching`, `domain`, `application`, `adapter`
  - Tests: `BaseIntegrationTest` (Postgres 18 Testcontainers), `MatchingServiceApplicationTests`, `ArchitectureTest` (Hexagonal + Spring production guardrails)

## 2. Plain-English Explanation & Concepts Taught
Before writing any business logic, we wire up the empty service shell and **turn on the architecture police first**:
- **Hexagonal Boundaries in ArchUnit:** `domain` must never import Spring (`org.springframework..`), JPA (`jakarta.persistence..`), or Jackson (`tools.jackson..`); `application` must never import `adapter`; controllers must never touch repositories or Swagger annotations.
- **Production Config Traps:** `open-in-view: false`, `ddl-auto: validate`, `fail_on_pagination_over_collection_fetch: true`, and `@NullMarked` packages are verified on day one.

## 3. Edge Cases to Think Through
- Does the Spring context boot cleanly against an empty `matching_db` with `ddl-auto: validate` and Flyway enabled?
- Does `ArchitectureTest` fail immediately if someone accidentally imports `@Service` or `@Entity` inside `domain`?
- Does `spotbugsMain` + `NullAway` pass cleanly on an almost-empty Hexagonal module?

## 4. Verification & Sign-Off Gate
- Run: `.\gradlew.bat :services:matching-service:spotlessApply :services:matching-service:check`
- **Review Gate:** Inspect `ArchitectureTest` and `application.yaml` together before moving to [`007b`](./007b-matching-domain-types-and-price-queue.md).

## 5. Locked Decisions & Implementation Notes
- **Hexagonal Boundaries & Package-Level Nullability:** Placed `@NullMarked` in `package-info.java` across root, `domain`, `application`, and `adapter` packages so NullAway checks all production code strictly.
- **Empty-Module ArchUnit Fix:** `noFieldInjectionAutowired` and `constructorInjectionOnly` failed when `matching-service` had zero fields yet; fixed via `.allowEmptyShould(true)` (`docs/bug-log.md`).
- **Java 25 Entry Point & `@NullMarked` Hygiene:** Removed redundant `public` on `MatchingServiceApplication#main` and redundant `@NonNull` on `TimeZoneInitializer#initialize` flagged by JetBrains MCP `lint_files`.
- **Related ADR:** [ADR-005: Phase 1 Matching Engine Architecture](../decisions/005-phase1-matching-engine-architecture.md).
