# Task: Clean OpenAPI Contracts & Adaptive Javadoc/Comment Standard

## Goal
Establish a persistent, self-adapting documentation workflow and keep REST controllers thin by extracting OpenAPI annotations into `*Api` interfaces, DTO schemas, and a global `OpenApiConfig` customizer, while enriching cross-cutting contracts, filters, and complex internals with high-signal Javadocs and comments.

## Affected Services & Contract Impact
- **Affected Modules:** `libs/platform-contracts`, `services/api-gateway`, `services/sample-service`, `.ai/`, `docs/tasks/`, `AGENTS.md`
- **API / Route Changes:** None (only enriches `/v3/api-docs` metadata cleanly).
- **Contract / Event Impact:** Javadoc additions only on `TracingHeaders`, `ProblemDetails`, and `DomainEvent` (zero binary/API breaking changes).
- **Database / Flyway Impact:** None.

## Implementation Plan
1. **Persistent Adaptive Workflow (`.ai/` & `AGENTS.md`):**
   - Create `.ai/developer-profile.md` tracking what the developer already understands (skip boilerplate) vs. concepts requiring thorough Javadoc/inline explanation (headers, `ProblemDetail`, filters/MDC, service-layer invariants, JPA/AOP traps).
   - Create `.ai/skills/documentation-and-openapi.md` defining:
     - Thin-controller OpenAPI architecture (`*Api` interfaces + DTO `@Schema` + global `OpenApiConfig`).
     - Purposeful Javadoc and comment rules calibrated to `.ai/developer-profile.md`.
   - Register the skill and profile in `AGENTS.md`, `.ai/README.md`, and `.ai/skills/new-microservice.md`.
2. **Skinny-Controller OpenAPI (`services/sample-service`):**
   - Extract `HealthController` Swagger annotations into `HealthApi` interface (`@Tag`, `@Operation`, `@ApiResponses`) and make `HealthController implements HealthApi` with zero `io.swagger` imports.
   - Add `@Schema` metadata on `HealthResponse`, `ApiResponse`, and `PageResponse`.
   - Enhance `OpenApiConfig` with `OpenApiCustomizer` and `OperationCustomizer` to register shared `ProblemDetail` schema, `X-Correlation-Id` response header, and default `400`/`500` error responses globally.
   - Enforce thin controllers in `ArchitectureTest` (`controllersMustNotCarryOpenApiAnnotations`).
   - Verify `/v3/api-docs` output in `HealthIntegrationTest`.
3. **High-Signal Javadoc & Comments:**
   - Document `TracingHeaders`, `ProblemDetails`, `DomainEvent`, `CorrelationIdFilter`, `CorrelationIdMdcFilter`, `GlobalExceptionHandler`, `JacksonConfig`, and `OpenApiConfig` with architectural intent, security invariants, and non-obvious gotchas.

## Verification Plan
- Full monorepo verification (Docker running): `.\gradlew.bat spotlessApply check`
