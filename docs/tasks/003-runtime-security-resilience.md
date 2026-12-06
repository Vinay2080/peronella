# Task: Runtime Security, Rate Limiting & Resilience (Phase 3 — Backlog)

- **Status:** Planned (deferred until domain services, auth provider, and write APIs are introduced)
- **Prerequisite:** Phases 1 (`001-prod-baseline-guardrails.md`) and 2 (`002-ci-and-supply-chain.md`) merged to `main`.

## Goal
Add production runtime edge protection, inter-service resilience, and safe retry/event guarantees once business endpoints and an identity provider exist.

## Affected Services & Contract Impact
- **Affected Modules:** `libs/platform-contracts` (additive event/tracing headers if needed), `services/api-gateway`, `services/sample-service`, future `services/*`, `compose.yaml` (Redis for gateway rate limiting).
- **API / Route Changes:** Protected routes require `Authorization: Bearer <jwt>`; rate-limited routes return `429 Too Many Requests` (`ProblemDetail`); circuit-breaker fallbacks return `503 Service Unavailable` (`ProblemDetail`).
- **Contract / Event Impact:** `Idempotency-Key` request header convention; immutable `DomainEvent` records persisted via service-owned outbox tables.
- **Database / Flyway Impact:** New versioned `V*__*.sql` migrations per stateful service for `idempotency_keys` and/or `outbox_events`.

## When to Implement
- **Phase 3a (Auth + Resilience):** Trigger when adding an OAuth2/OIDC identity provider (Keycloak, Auth0, Cognito) or the first protected domain microservice.
- **Phase 3b (Rate Limit + Idempotency + Outbox):** Trigger when adding the first state-changing (`POST` / `PUT` / `DELETE`) endpoints or cross-service domain events.

## Remaining Work Checklist

### Phase 3a — Authentication, Authorization & Resilience
- [ ] Add `spring-boot-starter-oauth2-resource-server` (`spring-boot-starter-security`) to `api-gateway` and domain services with stateless JWT validation (`SessionCreationPolicy.STATELESS`).
- [ ] Permit unauthenticated access only to `/actuator/health/liveness` and `/actuator/health/readiness`; require auth/internal network rules for `/actuator/prometheus`, `/actuator/metrics`, `/actuator/flyway`, Swagger UI (dev/staging only), and `/api/v1/**`.
- [ ] Propagate JWT / security context downstream through `api-gateway` and standardize `401` / `403` responses as RFC 7807 `ProblemDetail` with `X-Correlation-Id`.
- [ ] Update slice & integration tests with `spring-security-test` (`SecurityMockMvcRequestPostProcessors.jwt()` / mock `JwtDecoder`).
- [ ] Configure Resilience4j (`spring-cloud-starter-circuitbreaker-resilience4j`) circuit breakers and timeouts on gateway routes and inter-service `RestClient` calls (retries restricted strictly to idempotent `GET` or `Idempotency-Key` calls).

### Phase 3b — Rate Limiting, Idempotency & Outbox
- [ ] Add Redis to `compose.yaml` and Testcontainers; enable gateway `RequestRateLimiter` keyed by authenticated subject or client IP.
- [ ] Enforce `Idempotency-Key` handling on non-idempotent `POST` endpoints using a Flyway-migrated `idempotency_keys` table (or Redis) per service.
- [ ] Add transactional outbox (`outbox_events` Flyway migration + poller/CDC) in stateful services publishing `db.peronella.contracts.event.DomainEvent` records.

## Verification Checklist (Future Sign-Off)
- [ ] Unauthenticated requests to `/api/v1/**`, `/actuator/prometheus`, and `/actuator/flyway` return `401` RFC 7807 `ProblemDetail`.
- [ ] `/actuator/health/liveness` and `/actuator/health/readiness` remain `200 OK` without credentials.
- [ ] Simulated downstream timeouts open the Resilience4j circuit breaker and return `503` `ProblemDetail` rather than hanging threads.
- [ ] Burst requests past quota return `429 Too Many Requests`.
- [ ] Replayed `POST` requests with the same `Idempotency-Key` return the original response without duplicating DB rows.
- [ ] Full verification passes: `.\gradlew.bat spotlessApply check` (Spotless, Error Prone, NullAway, SpotBugs + FindSecBugs, ArchUnit, Testcontainers).
