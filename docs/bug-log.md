# Bug Log & Recurring Pitfalls

Append a structured entry below before merging to `main` whenever we fix a runtime/contract bug **or** uncover a non-trivial dev-time, static-analysis, Break-It review, concurrency, or infrastructure pitfall (see `.ai/skills/bug-fix-and-log.md` and `.ai/skills/execution-protocol.md`).

## Templates

### Post-Merge / `fix/` Bug Template
```markdown
### [YYYY-MM-DD] <Short Bug Title>
- **Date:** YYYY-MM-DD
- **Branch / Commit:** `<branch-name>` / `<commit-sha>`
- **Affected Service(s):** `<service-name(s)>`
- **Symptom:** What failed or behaved unexpectedly.
- **Root Cause:** Underlying technical reason for the failure.
- **Contract / DB Impact:** None, or describe DTO/event/Flyway migration changes.
- **Fix:** Concise summary of the code/config change.
- **Verification Test:** `<TestClass#testMethod>` and exact verification command run.
```

### Dev-Caught Issue / Recurring Pitfall Template
```markdown
### [YYYY-MM-DD] <Sub-Phase / Scope> — <Short Pitfall Title>
- **Category:** `ArchUnit` | `SpotBugs` | `NullAway` | `Docker/Postgres` | `MCP` | `Break-It` | `Concurrency`
- **Symptom:** Exact error or failure encountered during build, inspection, or Break-It pass.
- **Root Cause:** Why it happened.
- **Fix & Prevention:** What we changed and how to avoid repeating it.
- **Proof:** Exact command or test confirming the fix.
```

---

## Entries (Post-Merge / `fix/` Branches)

### [2026-12-06] Missing ISO-8601 UTC timestamp in sample-service health response
- **Date:** 2026-12-06
- **Branch / Commit:** `fix/sample-service/add-health-timestamp` / `fix(sample-service): include utc timestamp in health response`
- **Affected Service(s):** `sample-service` (verified downstream pass-through in `api-gateway`)
- **Symptom:** `GET /api/v1/sample/health` returned only `status` and `service`, omitting an ISO-8601 UTC `timestamp` field.
- **Root Cause:** `HealthResponse` only defined `(String status, String service)` and `HealthController#health()` did not populate `Instant.now()`.
- **Contract / DB Impact:** Additive DTO change on `HealthResponse` (`Instant timestamp` serialized as ISO-8601 UTC string via Jackson `DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS` disabled); no `libs/platform-contracts` changes and no Flyway/database changes.
- **Fix:** Added `java.time.Instant timestamp` to `db.peronella.sample.health.HealthResponse` and populated `Instant.now()` in `db.peronella.sample.health.HealthController#health()`.
- **Verification Test:** `HealthIntegrationTest#healthEndpointReturnsUpStatusWithDatabaseContextAndUtcTimestamp`, `HealthControllerTest#healthEndpointReturnsUpStatus`, and `ApiGatewayRoutingTest#routesSampleHealthAndPropagatesTraceAndCorrelationHeaders` via `.\gradlew.bat spotlessApply :services:sample-service:check :services:api-gateway:check` (plus full `.\gradlew.bat spotlessApply check`).

### [2026-12-16] Review Blockers: `TradeExecutedV1` `takerSide`, MVC 4xx Handling, `OrderNode` Guards & Gateway Header Smuggling
- **Date:** 2026-12-16
- **Branch / Commit:** `fix/platform/review-blockers` / `fix(platform): resolve C1, M1-M4, and m1 review blockers`
- **Affected Service(s):** `libs/platform-contracts`, `services/matching-service`, `services/sample-service`, `services/api-gateway`
- **Symptom:** (1) `TradeExecutedV1` omitted `takerSide`, blocking Phase 2 buyer/seller identification; (2) `GlobalExceptionHandler` was shadowed by Spring Boot `ProblemDetailsExceptionHandler` (stripping `errors`/`timestamp`/`correlationId`) and turned `MethodArgumentTypeMismatchException` into `500`; (3) `OrderNode` allowed `priceMicros * originalQuantity` `long` overflow and `BID` with `null` `holdId`; (4) `CorrelationIdFilter` skipped `CorrelationIdRequestWrapper` when multiple `X-Correlation-Id` headers were sent; (5) `spotbugs-exclude.xml` used `~.*\.*` instead of `~.*\..*` and suppressed `EI_EXPOSE_REP` on `*Service`.
- **Root Cause:** Missing `OrderSide takerSide` field on `TradeExecutedV1`; `GlobalExceptionHandler` did not extend `ResponseEntityExceptionHandler` (`@ConditionalOnMissingBean` keeps Spring Boot's default handler active at `@Order(0)`); `OrderNode` lacked cross-field invariants; `CorrelationIdFilter` checked `getHeader()` instead of `getHeaders()`; SpotBugs filter regex typo.
- **Contract / DB Impact:** Added non-null `OrderSide takerSide` to `TradeExecutedV1` in `libs/platform-contracts` (no Flyway/DB changes).
- **Fix:** Added `takerSide` to `TradeExecutedV1`; extended `ResponseEntityExceptionHandler` + handled `MethodArgumentTypeMismatchException` in `GlobalExceptionHandler`; enforced `BID`/`ASK` `holdId` invariants and `priceMicros <= Long.MAX_VALUE / originalQuantity` in `OrderNode`; checked `Collections.list(request.getHeaders(...)).size() == 1` in `CorrelationIdFilter`; tightened `spotbugs-exclude.xml` to `~.*\..*` + `EI_EXPOSE_REP2` without `*Service`.
- **Verification Test:** `ExchangeEventsTest`, `ProblemDetailsTest`, `PriceLevelQueueTest`, `GlobalExceptionHandlerTest`, `CorrelationIdFilterTest`, and `ApiGatewayRoutingTest` via `.\gradlew.bat spotlessApply check --no-daemon`.

---

## Recurring Pitfalls & Dev-Caught Issues

### [2026-12-06] Build Refactor — Stale Gradle build outputs after `build-logic` migration
- **Category:** `SpotBugs` / Gradle
- **Symptom:** Incremental build after replacing root `subprojects {}` with `build-logic/` failed with missing symbol errors in `compileTestJava` and missing class files in `spotbugsMain`.
- **Root Cause:** Old class/task outputs from the pre-convention layout remained in `build/` directories.
- **Fix & Prevention:** Run `.\gradlew.bat clean spotlessApply check --no-daemon` once whenever convention plugins (`build-logic/`) or Java toolchain configs change.
- **Proof:** `.\gradlew.bat clean spotlessApply check --no-daemon` passed (`BUILD SUCCESSFUL`).

### [2026-12-07] Phase 0 — Docker Postgres skips `init-databases.sql` on existing volumes
- **Category:** `Docker/Postgres`
- **Symptom:** Newly added databases (`matching_db`, `ledger_db`, `market_data_db`) are missing when running services locally against an existing Postgres container volume.
- **Root Cause:** Official Postgres Docker images execute scripts in `/docker-entrypoint-initdb.d/` (`infra/postgres/init-databases.sql`) only when initializing an empty data directory.
- **Fix & Prevention:** Reset local Docker volume once (`docker compose down -v && docker compose up -d`) whenever `init-databases.sql` adds a database (note: Testcontainers runs are unaffected because each test container starts fresh).
- **Proof:** Verified `compose.yaml` (`docker compose config -q`) and Testcontainers Postgres 18 startup in `MatchingServiceApplicationTests`.

### [2026-12-08] Sub-Phase 007a — ArchUnit field rules fail on empty scaffold modules
- **Category:** `ArchUnit`
- **Symptom:** `ArchitectureTest#noFieldInjectionAutowired` and `ArchitectureTest#constructorInjectionOnly` failed on `matching-service` before any class declared fields.
- **Root Cause:** ArchUnit fails a rule by default when the `that()` / `classes()` / `fields()` selector matches zero elements.
- **Fix & Prevention:** Chain `.allowEmptyShould(true)` on rules inside empty/scaffolded service slices in `services/matching-service/src/test/java/db/peronella/matching/ArchitectureTest.java`.
- **Proof:** `.\gradlew.bat :services:matching-service:spotlessApply :services:matching-service:check --no-daemon` (`BUILD SUCCESSFUL`).

### [2026-12-10] Tooling — JetBrains `lint_files` & negative-null-test `DataFlowIssue` traps
- **Category:** `MCP`
- **Symptom:** `lint_files --files ["a.java", "b.java"]` threw JSON parser errors on spaces after commas and timed out when batching 3+ large test files; literal `null` negative-path tests in `PriceLevelQueueTest` triggered `DataFlowIssue` warnings under `@NullMarked`.
- **Root Cause:** `jetbrains_air_ide` expects a compact JSON array with no spaces (`["a.java","b.java"]`) and works fast on `1–2` files/call; IntelliJ inspects `null` passed to `@NullMarked` parameters even inside `assertThatThrownBy`.
- **Fix & Prevention:** Documented exact syntax and `1–2` file cap in `.ai/skills/execution-protocol.md`; annotated intentional `NullPointerException` contract test methods in tests with `@SuppressWarnings("DataFlowIssue")`.
- **Proof:** `lint_files --files ["services/matching-service/src/test/java/db/peronella/matching/domain/PriceLevelQueueTest.java"]` returned `{"items":[]}`.

### [2026-12-14] Sub-Phase 007b — SpotBugs `EI_EXPOSE_REP` / `EI_EXPOSE_REP2` & partial `append` atomicity
- **Category:** `SpotBugs` / `Break-It`
- **Symptom:** `spotbugsMain` failed with 3 `EI_EXPOSE_REP`/`EI_EXPOSE_REP2` warnings on `PriceLevelQueue#peekHead()` and `#append(OrderNode)`; adversarial Break-It review also noticed `Math.incrementExact(size)` ran *after* attaching doubly-linked pointers in `PriceLevelQueue#append`.
- **Root Cause:** `OrderNode` is mutable, and `spotbugs-exclude.xml` intentionally does **not** suppress `EI_EXPOSE_REP` on `domain/` classes; keeping `PriceLevelQueue` mutators `public` exposed mutable internal nodes across package boundaries.
- **Fix & Prevention:** Kept `OrderNode` mutable fields `private`, scoped `PriceLevelQueue#peekHead`/`append`/`remove`/`decrementHead` to package-private inside `db.peronella.matching.domain`, and computed `Math.incrementExact(size)` + `Math.addExact(totalQuantity, remaining)` before mutating any pointer.
- **Proof:** `.\gradlew.bat :services:matching-service:spotlessApply :services:matching-service:check --no-daemon` (`spotbugsMain` + `PriceLevelQueueTest` including 300-step randomized differential FIFO model passed).

### [2026-12-16] Sub-Phase 007c — Snapshot `EI_EXPOSE_REP` & `lastMarketSeq` Overflow Atomicity
- **Category:** `SpotBugs` / `Break-It`
- **Symptom:** `spotbugsMain` flagged 6 `EI_EXPOSE_REP`/`EI_EXPOSE_REP2` warnings on `LimitOrderBook.BookSnapshot` and `PriceLevelSnapshot`; Break-It review also found `lastMarketSeq` incremented before `PriceLevelQueue#append` could throw `ArithmeticException` on `totalQuantity` overflow.
- **Root Cause:** Passing `List.copyOf(...)` into a record constructor without a compact constructor still leaves SpotBugs assuming the record field holds a caller-mutable `List`; advancing `lastMarketSeq` at the top of `placeOrder` mutated state before `finalizeOrderPlacement` completed.
- **Fix & Prevention:** Added `List.copyOf` compact constructors directly on `BookSnapshot` and `PriceLevelSnapshot`, typed internal book parameters as `NavigableMap` (ErrorProne `NonApiType`), and moved `lastMarketSeq = cmd.marketSeq()` after `finalizeOrderPlacement`.
- **Proof:** `.\gradlew.bat :services:matching-service:spotlessApply :services:matching-service:check --no-daemon` (`LimitOrderBookInvariantTest#failedOverflowAppendDoesNotAdvanceLastMarketSeq` + `spotbugsMain` passed).
