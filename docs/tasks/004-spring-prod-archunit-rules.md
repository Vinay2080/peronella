# Task: Spring Boot Production Best-Practice Config & ArchUnit Rules

## Goal
Enforce Spring Boot 4 / Java 25 production best practices mechanically via ArchUnit rules and service configuration defaults across `libs/platform-contracts`, `services/api-gateway`, and `services/sample-service`.

## Affected Services & Contract Impact
- **Affected Modules:** `libs/platform-contracts` (ArchUnit only), `services/api-gateway`, `services/sample-service`
- **API / Route Changes:** None.
- **Contract / Event Impact:** None.
- **Database / Flyway Impact:** None (Hibernate in-memory collection pagination guard only).

## Implementation Plan
1. **Service Production Config (`application.yaml`):**
   - Enable Java 25 virtual threads (`spring.threads.virtual.enabled: true`) in both `api-gateway` and `sample-service`.
   - Enable Hibernate `hibernate.query.fail_on_pagination_over_collection_fetch: true` in `sample-service` to prevent silent in-memory OOM pagination.
   - Make OTel trace sampling env-configurable (`${OTEL_TRACING_SAMPLING_PROBABILITY:1.0}`).
2. **ArchUnit Rules (`sample-service`, `api-gateway`, `platform-contracts`):**
   - Enforce `@RestControllerAdvice` placement in `..common.exception..` and prohibit `@ExceptionHandler` directly inside controllers.
   - Enforce `@Transactional` only on `public` `@Service` methods (ban on controllers, ban `jakarta.transaction.Transactional`, prevent same-class AOP proxy self-invocation via `ProxyRules`).
   - Enforce `@Configuration(proxyBeanMethods = false)` on non-`@SpringBootApplication` configuration classes.
   - Enforce `@Valid`/`@Validated` on controller `@RequestBody` parameters.
   - Enforce cycle-free feature slices under `db.peronella.sample.(*)..`.
   - Ban legacy `java.util.Date` and `java.util.Calendar` in favor of `java.time.*` across all modules.

## Verification Plan
- Full monorepo check (Docker running): `.\gradlew.bat spotlessApply check`
