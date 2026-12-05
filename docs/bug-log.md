# Bug Log

Append a structured entry below for every bug fix before merging to `main` (see `.ai/skills/bug-fix-and-log.md`).

## Entry Template

```markdown
## [YYYY-MM-DD] <Short Bug Title>
- **Date:** YYYY-MM-DD
- **Branch / Commit:** `<branch-name>` / `<commit-sha>`
- **Affected Service(s):** `<service-name(s)>`
- **Symptom:** What failed or behaved unexpectedly.
- **Root Cause:** Underlying technical reason for the failure.
- **Contract / DB Impact:** None, or describe DTO/event/Flyway migration changes.
- **Fix:** Concise summary of the code/config change.
- **Verification Test:** `<TestClass#testMethod>` and exact verification command run.
```

---

## Entries

### [2026-12-06] Missing ISO-8601 UTC timestamp in sample-service health response
- **Date:** 2026-12-06
- **Branch / Commit:** `fix/sample-service/add-health-timestamp` / `fix(sample-service): include utc timestamp in health response`
- **Affected Service(s):** `sample-service` (verified downstream pass-through in `api-gateway`)
- **Symptom:** `GET /api/v1/sample/health` returned only `status` and `service`, omitting an ISO-8601 UTC `timestamp` field.
- **Root Cause:** `HealthResponse` only defined `(String status, String service)` and `HealthController#health()` did not populate `Instant.now()`.
- **Contract / DB Impact:** Additive DTO change on `HealthResponse` (`Instant timestamp` serialized as ISO-8601 UTC string via Jackson `DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS` disabled); no `libs/platform-contracts` changes and no Flyway/database changes.
- **Fix:** Added `java.time.Instant timestamp` to `db.peronella.sample.health.HealthResponse` and populated `Instant.now()` in `db.peronella.sample.health.HealthController#health()`.
- **Verification Test:** `HealthIntegrationTest#healthEndpointReturnsUpStatusWithDatabaseContextAndUtcTimestamp`, `HealthControllerTest#healthEndpointReturnsUpStatus`, and `ApiGatewayRoutingTest#routesSampleHealthAndPropagatesTraceAndCorrelationHeaders` via `.\gradlew.bat spotlessApply :services:sample-service:check :services:api-gateway:check` (plus full `.\gradlew.bat spotlessApply check`).
