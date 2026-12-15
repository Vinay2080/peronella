# Skill: Mandatory MCP-First Execution Protocol

This document defines the **deterministic, mandatory execution loop** for planning, implementing, inspecting, testing, documenting, and merging any code or configuration change in `peronella` (Java 25 + Spring Boot 4.2.0 / Spring Framework 7 + Gradle Multi-Project).

> **Docs-Only Fast Path:** If a change touches **only** documentation/guide files (`docs/**`, `*.md`, `.ai/**`) and modifies zero code, SQL, YAML/JSON config, Gradle, or CI files, skip the 9-step loop below (no upfront branch, no MCP Java lint, no TDD/Gradle run) and edit directly on the current branch; create `chore/docs/<slug>` only at commit time and `--no-ff` merge into `main`.
>
> **Comments/Javadoc-Only Fast Path:** If a `.java` change modifies **only** comments/Javadoc (zero executable code, imports, signatures, or annotations), skip TDD, break-it loops, and Docker/Testcontainers `:check` (MCP `get_file_problems` optional). You MUST still verify each touched `.java` file stays `<= 400` lines (if `> 400`, stop and split on a full code branch), run `.\gradlew.bat :<module>:spotlessApply :<module>:compileJava :<module>:compileTestJava`, and branch `chore/<module>/<slug>` before committing and `--no-ff` merging into `main`.

---

## 1. Preconditions (Hard Gates Before Starting)

Before creating a branch or modifying any file:

1. **Clean Baseline Gate:** `git status` MUST be clean on `main` (commit and merge any completed previous changes before starting new work).
2. **Product & Task Alignment:** Read [`docs/product-spec.md`](../../docs/product-spec.md) and the active phase/sub-phase spec in [`docs/tasks/`](../../docs/tasks/README.md). Never work off-spec or refactor unrelated code silently.
3. **Profile Calibration:** Read [`.ai/developer-profile.md`](../developer-profile.md) and [`.ai/skills/documentation-and-openapi.md`](./documentation-and-openapi.md) so Javadoc and inline comments match the developer's needs.
4. **Toolchain Check:** Confirm Docker Desktop is running when Postgres Testcontainers tests are required (`docs/decisions/002-testing-strategy.md`), and check whether JetBrains Air IDE MCP (`jetbrains_air_ide`) is responsive.

---

## 2. Sequential 9-Step Execution Loop (Plan Review -> TDD -> MCP -> Break-It -> Merge)

Execute these steps in exact order for every task or sub-phase:

```text
[Step 1: Branch Isolation]       git checkout -b feat|fix|chore/<scope>/<slug> from clean main
        │
        ▼
[Step 2: Plan & Eng Review]      decision-first-design.md (options + trade-offs + wait for choice)
        │                        + spec-before-code.md (>1 service or >3 files) + global plan-eng-review
        ▼
[Step 3: Pre-Edit MCP Triage]    get_file_problems + lint_files (1–2 files/call) on existing files
        │                        Auto-fix minor lint/style; STOP & ASK user for major/behavioral bugs
        ▼
[Step 4: TDD & Implementation]   RED (failing test first) -> GREEN (minimal Java 25 / Boot 4.2 code) -> REFACTOR
        │                        ~400-line/file & ~40-line/method cap; profile-calibrated Javadocs + *Api/@Schema
        ▼
[Step 5: Post-Edit MCP Loop]     get_file_problems + lint_files immediately after each file edit (1–2 files/call)
        │                        Fix ALL introduced errors/warnings before moving to the next file
        ▼
[Step 6: Proportional Testing]   Unit -> @WebMvcTest/@DataJpaTest -> Testcontainers/Chaos (phase gates)
        │                        + Spotless (palantirJavaFormat wins formatting) + Gradle module check
        ▼
[Step 7: Review & Break-It Loop] Adversarial review (global review/code-reviewer + the-fool): try to break
        │  ▲                     invariants/edge cases. If anything cracks: failing test -> fix -> Steps 5–6 -> repeat
        │  └─────────────────────┘
        ▼
[Step 8: State, ADR & Bug Sync] Update docs/tasks/ [x] + Locked Decisions & Implementation Notes,
        │                        docs/decisions/00X-*.md (for major decisions), docs/bug-log.md (bugs & pitfalls),
        │                        .ai/developer-profile.md, and service AGENTS.md / OpenAPI if routes changed
        ▼
[Step 9: Verify & Merge]         Fresh verification proof (.\gradlew.bat spotlessApply check) -> sign-off ->
                                 commit -> git merge --no-ff to main -> delete branch
```

### Mandatory TDD & Break-It Rules (Steps 4 & 7)
1. **TDD First (Red-Green-Refactor):** For behavioral features and bug fixes (exempting pure config/markdown/scaffold slices), write a failing test first, watch it fail for the expected reason (**RED**), implement the minimal clean code (**GREEN**), then **REFACTOR** while keeping all tests green.
2. **Adversarial Break-It Pass (Step 7):** After tests go green, inspect the diff with a skeptical eye (checking boundaries, nullability, overflow, concurrency, error paths, and security). Whenever a flaw or missing edge case is found, loop back through **Step 4 -> Step 5 -> Step 6** with a failing regression test first and log real bugs in `docs/bug-log.md`.
3. **Fresh Proof Before Sign-Off (Step 9):** Never claim completion or passing tests without running the exact verification command **after the final edit** and observing exit code `0`.

---

## 3. JetBrains Air IDE MCP Priority & Token-Aware Fallback

**Rule:** Always prefer `jetbrains_air_ide` (`execute_tool`) for Java/Spring symbol discovery, library Javadoc/source inspection, and file diagnostics **unless** the IDE is offline or an MCP call causes timeouts or excessive token bloat.

### Verified `jetbrains_air_ide` Commands (`execute_tool`)
| Purpose | Command Syntax | Notes |
| --- | --- | --- |
| Symbol search | `search_symbol --q "<Symbol>"` | First choice before shell `grep`/`rg` for classes/methods |
| Library source & Javadoc | `get_symbol_info --filePath "<relPath>" --line <N> --column <N>` | Reads exact Spring Boot 4.2 / JDK 25 signatures & docs |
| Fast syntax/error check | `get_file_problems --filePath "<relPath>"` | Run before & immediately after editing a file |
| Full IDE inspections | `lint_files --files ["<relPath>"]` | **1–2 files/call, no spaces inside array** (e.g., `["a.java","b.java"]`); 3+ large test files can time out |
| Run configs | `get_run_configurations` / `execute_run_configuration` | Inspect or trigger IDE test/build configurations |

### Pre-Edit & Post-Edit Inspection Rules
1. **Pre-Edit Triage (Step 3):** Before editing an existing file, inspect it with `get_file_problems` and `lint_files`.
   - **Minor warnings** (unused import, redundant Java 25 `public` on `main`, redundant `@NonNull` in `@NullMarked`): fix cleanly.
   - **Major or behavioral bugs** (wrong logic, concurrency bug, broken contract): **stop and ask the user** before altering behavior outside scope.
2. **Post-Edit Loop (Step 5):** Immediately after editing each file (or tight `1–2` file slice), run `get_file_problems` + `lint_files` and resolve every new error and warning before proceeding.
   - *Known false positive note:* IntelliJ may flag `@ArchTest static final ArchRule` fields in `*ArchitectureTest.java` as `unused` if JUnit/ArchUnit entry-point annotations are not registered in local IDE settings; verify no real errors/warnings exist alongside them.
3. **Formatter Precedence:** `peronella.java-conventions` enforces `palantirJavaFormat` via Spotless. Always let `.\gradlew.bat :<module>:spotlessApply` be the canonical formatter before verification and commits so IDE formatting and Spotless never ping-pong.
4. **Explicit Fallback Rule:** If IntelliJ is closed/unreachable, `lint_files` times out, or MCP output exceeds useful context budget, explicitly state that you are falling back to CLI (`rg`, `view_file`, `.\gradlew.bat :<module>:spotlessApply :<module>:compileJava :<module>:compileTestJava`).

---

## 4. Modern Java 25 & Spring Boot 4.2 / Framework 7 Standards

Always write idiomatic, non-deprecated APIs aligned with Peronella's stack (`Java 25 LTS`, `Spring Boot 4.2.0`, `Spring Framework 7`, `Jackson 3`, `JSpecify`, `JUnit 6`):

### Java 25 Standards
- **Data & Domain Modeling:** Use `record` for immutable DTOs, commands, events, value objects, and test fixtures. Use `sealed` interfaces/classes + exhaustive pattern-matching `switch` (`->`), record patterns, `when` guards, and `_` unnamed variables (`JEP 456`) where appropriate.
- **Collections & Strings:** Use `SequencedCollection` / `SequencedMap` (`getFirst()`, `getLast()`, `reversed()`) instead of `.get(0)` or `.get(list.size() - 1)`. Use immutable factories (`List.of()`, `Set.of()`, `Map.of()`) and text blocks (`"""`) for multi-line SQL/JSON.
- **Time & Concurrency:** Use `java.time.*` (`Instant`, `Duration`, UTC) — **never** `java.util.Date` or `java.util.Calendar`. Prefer `ScopedValue` (`JEP 506`) over `ThreadLocal` on virtual threads; avoid `synchronized` around blocking/I/O operations on virtual threads (prefer `ReentrantLock` or lock-free patterns).
- **Modern Entry Points & No Preview Flags:** Omit redundant `public` on `static void main(String[] args)` when appropriate (`Java 25`), and **never** rely on `--enable-preview` APIs (e.g., preview Structured Concurrency or Stable Values) in production modules without an explicit ADR.

### Spring Boot 4.2.0 / Spring Framework 7 Standards
- **Nullability (JSpecify + NullAway):** Annotate every package with `@NullMarked` (`package-info.java`) and use `org.jspecify.annotations.Nullable` ONLY. **Never** import `org.springframework.lang.*` or omit `@Nullable` on nullable fields/returns. Avoid redundant `@NonNull` inside `@NullMarked` packages.
- **JSON (Jackson 3):** Use `tools.jackson.*` (`JsonMapper`, `JsonMapperBuilderCustomizer`, `JacksonException`) ONLY. **Never** import legacy Jackson 2 `com.fasterxml.jackson.databind.*`, `com.fasterxml.jackson.core.*`, or `com.fasterxml.jackson.datatype.*`. (Jackson annotations in `com.fasterxml.jackson.annotation.*` such as `@JsonProperty` remain valid in Jackson 3.)
- **HTTP Clients & Testing:** Use `RestClient` / `@HttpExchange` in production and `RestTestClient` / `MockMvcTester` in tests. **Never** use `RestTemplate` or `TestRestTemplate`.
- **Spring Test Mocking:** Use `@MockitoBean` and `@MockitoSpyBean`. **Never** use removed Spring Boot 3 `@MockBean` or `@SpyBean`.
- **Jakarta EE & Configuration:** Use `jakarta.*` packages (`jakarta.persistence`, `jakarta.validation`, `jakarta.annotation`, `jakarta.servlet`) — **never** `javax.*`. Always set `@Configuration(proxyBeanMethods = false)`, use constructor injection only (never `@Autowired` fields), annotate `@Transactional` only with `org.springframework.transaction.annotation.Transactional` on `@Service` methods (avoid self-invocation), keep `open-in-view: false`, and use `ddl-auto: validate` + Flyway.

> Several of these bans (`org.springframework.lang.*`, Jackson 2 `databind`/`core`, `javax.*`, `RestTemplate`, `TestRestTemplate`, `@MockBean`/`@SpyBean`, `Date`/`Calendar`, `@NullMarked`, `proxyBeanMethods = false`) are enforced automatically in every module's `*ArchitectureTest`.

---

## 5. Proportional Test Coverage, Modularity & Sign-Off Gates

1. **Proportional Test Scope (follows `.ai/skills/testing-strategy.md`):**
   - **Small pure-Java / domain slice (`007b`–`007d`):** Comprehensive JUnit 6 + AssertJ unit tests (including edge cases, boundaries, property/state invariants) + `ArchitectureTest`.
   - **Web / Persistence slice (`007e`–`007g`):** Add `@WebMvcTest` (including Bean Validation `400` and RFC 7807 `ProblemDetail`) and/or `@DataJpaTest` against real PostgreSQL Testcontainers (never H2).
   - **Service integration / Phase Gate (`007h`, Gateway, Cross-Service):** Full `BaseIntegrationTest` (`RestTestClient` + Flyway + Postgres 18), `ApiGatewayRoutingTest`, contract tests, crash-recovery replay, and virtual-thread concurrency stress tests.
2. **Modularity Budget:** Keep each sub-phase to `2–4` production classes (`docs/tasks/README.md`). Aim for `<= 400` lines per class and `<= 40` lines per method; extract cohesive collaborators rather than building god classes.
3. **Never Claim Done Without Fresh Proof:** Always run scoped verification (`.\gradlew.bat :<module>:spotlessApply :<module>:check`) after the last edit, and run full monorepo verification (`.\gradlew.bat spotlessApply check`) before merging to `main`.
4. **Learning & Review Gate:** Present changed files, edge cases verified, and test results to the developer; wait for sign-off before committing/merging or starting the next sub-phase.
