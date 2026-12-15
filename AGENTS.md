# Peronella Microservices Platform — Agent Guide

## Stack & Versions
- **Platform:** `peronella` | **Base Package:** `db.peronella`
- **Java:** 25 (LTS)
- **Spring Boot:** 4.2.0
- **Spring Cloud:** 2026.0.0 (Paddington)
- **Build System:** Gradle Multi-Project (Kotlin DSL)

## Monorepo Layout
- `build-logic/` & `gradle/libs.versions.toml` — Shared Gradle convention plugins (`peronella.java-conventions`, `peronella.spring-boot-service`) and centralized dependency/plugin versions.
- `libs/platform-contracts` — Plain Java library (`db.peronella.contracts`): RFC 7807 `ProblemDetail` helpers, tracing header constants, and `DomainEvent` record interfaces.
- `services/api-gateway` — Spring Cloud Gateway Server Web MVC (`db.peronella.gateway`, port `8080`).
- `services/sample-service` — Sample microservice (`db.peronella.sample`, port `8081`, DB `sample_db`).
- `services/matching-service` — Matching engine microservice (`db.peronella.matching`, port `8082`, DB `matching_db`, Hexagonal).
- `infra/postgres/init-databases.sql` & `compose.yaml` — Local PostgreSQL 18 (isolated DB per service), Apache Kafka KRaft (`localhost:9092`), Kafka UI (`localhost:8085`), and Grafana OpenTelemetry LGTM (`localhost:3000` UI, `localhost:4318` OTLP HTTP).
- `docs/` — Product spec (`docs/product-spec.md`), glossary (`docs/glossary/`), architecture catalogue, ADRs, bug log, and task specs.
- `.ai/skills/` — Modular AI engineering workflow guides.

## Strict Microservices Rules
0. **Mandatory MCP-First Execution Protocol (Hard Rule):** Follow [`.ai/skills/execution-protocol.md`](./.ai/skills/execution-protocol.md) on every change: clean `main` baseline before new work, plan/engineering review, TDD (`RED -> GREEN -> REFACTOR`), `jetbrains_air_ide` MCP pre-edit triage + post-edit per-file `get_file_problems`/`lint_files` loop (with token/offline fallback), modern Java 25 & Spring Boot 4.2 APIs, proportional tests, adversarial break-it review repeat loop, Spotless formatting, and state/doc sync before `--no-ff` merge.
1. **Product Spec Alignment (Hard Rule):** Read [`docs/product-spec.md`](./docs/product-spec.md) before planning any new microservice, contract, or feature. Stay strictly within the active phase and never invent off-spec services or skip invariant/concurrency tests.
2. **Decision-First Senior Design (Hard Rule):** Follow [`.ai/skills/decision-first-design.md`](./.ai/skills/decision-first-design.md) before planning or coding any feature, contract, schema, or refactor. Always explain clearly what we are doing, present **all viable options with senior-level trade-offs**, and let the user decide before locking specs or writing code.
3. **Database-per-Service:** A service must NEVER query another service's database, share schema tables, or share JPA `@Entity` classes.
4. **Contracts Library Purity (`libs/platform-contracts`):** May ONLY hold immutable contracts, `DomainEvent` interfaces/records, tracing constants, and RFC 7807 `ProblemDetail` helpers. NEVER place Spring `@Service`, `@Repository`, `@Controller`, `@RestController`, or `@Entity` classes inside `libs/platform-contracts`.
5. **Package-by-Feature / Hexagonal Boundaries:** Organize `sample-service` and `market-data-service` by feature under `db.peronella.<service>.<feature>` (`common/` only for cross-cutting config, exception handling, and shared web DTOs), and organize algorithmic/financial cores (`matching-service`, `settlement-ledger-service`) using Hexagonal packages (`domain/`, `application/`, `adapter/`) per `docs/architecture.md`.
6. **Git & Migration Discipline:**
   - **Code & Config Changes:** NEVER commit directly to `main`. Always branch from `main` using `.ai/skills/git-branch-workflow.md`.
   - **Docs-Only Fast Path (`docs/**`, `*.md`, `.ai/**` with zero code/config/SQL/Gradle/CI changes):** Edit directly on the active branch (including `main`) without running Gradle/MCP code loops or TDD/break-it checks; at commit time, create `chore/docs/<slug>`, commit, and `--no-ff` merge into `main` so `.githooks/pre-commit` stays intact.
   - **Comments/Javadoc-Only Fast Path (`*.java` changes strictly limited to `//` or `/** ... */` text, zero code/imports/annotations/signatures changed):** Skip TDD/break-it loops and Docker/Testcontainers `:check`; verify the touched file stays `<= 400` lines (if `> 400`, stop and split on a full code branch), optionally run `get_file_problems`, run `.\gradlew.bat :<module>:spotlessApply :<module>:compileJava :<module>:compileTestJava`, then branch `chore/<module>/<slug>` at commit time and `--no-ff` merge into `main`.
   - NEVER edit or delete an already-applied Flyway migration (`V*__*.sql`); always add a new versioned migration.
   - NEVER skip tests (`-x test`) or bypass formatting/architecture checks on code/config changes.
7. **Testing Strategy:** Follow `.ai/skills/testing-strategy.md` (`docs/decisions/002-testing-strategy.md`): include unit, slice (`@WebMvcTest`/`@DataJpaTest`), Testcontainers PostgreSQL integration, ArchUnit tests (never H2), and phase-required concurrency/chaos invariant tests.
8. **Documentation & OpenAPI Discipline:** Follow `.ai/skills/documentation-and-openapi.md` and calibrate Javadoc/comment depth to `.ai/developer-profile.md`. Keep `@RestController` classes free of OpenAPI annotations (use `*Api` interfaces, DTO `@Schema`, and `OpenApiConfig` global customizers), and update `.ai/developer-profile.md` as the developer's familiarity evolves.

## Verification Commands
### Scoped Verification (Single Module — Fast)
Run on the service or library you modified:
```powershell
.\gradlew.bat :services:sample-service:spotlessApply :services:sample-service:check
.\gradlew.bat :services:api-gateway:spotlessApply :services:api-gateway:check
.\gradlew.bat :libs:platform-contracts:spotlessApply :libs:platform-contracts:check
```
On macOS/Linux:
```bash
./gradlew :services:<name>:spotlessApply :services:<name>:check
```

### Full Monorepo Verification
Run before merging to `main` or after touching `libs/platform-contracts` or root config (formats all modules with Spotless, verifies formatting, and runs unit, slice, ArchUnit, Gateway routing, and Testcontainers PostgreSQL integration tests):
```powershell
.\gradlew.bat spotlessApply check
```
On macOS/Linux:
```bash
./gradlew spotlessApply check
```

For CI / non-mutating verification:
```bash
./gradlew check
```

## Local Development
- Start PostgreSQL & OTel LGTM: `docker compose up -d`
- Start sample service: `.\gradlew.bat :services:sample-service:bootRun`
- Start API gateway: `.\gradlew.bat :services:api-gateway:bootRun`
