# Skill: Clean OpenAPI & Adaptive Javadoc/Comments

Always apply this skill alongside `.ai/developer-profile.md` when adding or updating endpoints, DTOs, services, filters, configs, or platform contracts.

---

## 1. OpenAPI Without Heavy Controllers

Controllers (`*Controller.java`) must stay focused on HTTP wiring, `@Valid` binding, and service delegation. Never clutter `@RestController` classes with `@Tag`, `@Operation`, `@ApiResponses`, `@Parameter`, or `@Schema`.

### Where Each OpenAPI Piece Lives
1. **API Interface (`<Feature>Api.java` in `db.peronella.<service>.<feature>`):**
   - Put `@Tag`, `@Operation`, `@ApiResponses`, and `@Parameter` on a clean interface `<Feature>Api`.
   - `<Feature>Controller` implements `<Feature>Api` and keeps only Spring MVC mapping annotations (`@RestController`, `@RequestMapping`, `@GetMapping`, `@Valid`, `@RequestBody`, etc.)—zero `io.swagger.v3.oas.annotations.*` imports.
   - This rule is enforced by ArchUnit (`controllersMustNotCarryOpenApiAnnotations`).
2. **DTO Records (`*Request.java`, `*Response.java`):**
   - Annotate DTOs and record components with `@Schema(description = "...", example = "...")`.
3. **Global Platform Contract (`common/config/OpenApiConfig.java`):**
   - Register shared cross-cutting OpenAPI elements once via `OpenApiCustomizer` and `OperationCustomizer`:
     - RFC 7807 `ProblemDetail` component schema (including `timestamp`, `correlationId`, and `errors`).
     - Shared `X-Correlation-Id` response header on all operations.
     - Default `400 Bad Request` and `500 Internal Server Error` error responses referencing `ProblemDetail`.
   - Feature APIs only declare endpoint-specific responses (`200`, `201`, `404`, `409`).

---

## 2. Adaptive Javadoc & High-Signal Comments

Read `.ai/developer-profile.md` before writing Javadocs or comments so depth matches what helps code review and onboarding fastest:

### What to Skip (Avoid Noise)
- Do **not** restate trivial code mechanics or basics listed under **Section 1** of `.ai/developer-profile.md` (e.g., *"Constructor injecting ServiceX"*, *"Handles GET /foo"*, *"Returns HealthResponse"*).

### Where to Write Thorough Javadocs & Inline Comments
Focus effort on **Section 2** of `.ai/developer-profile.md` and non-obvious code:
1. **Class / Interface Javadocs** on services, filters, exception handlers, config classes, `*Api` interfaces, DTOs, and `libs/platform-contracts` types:
   - **Role:** What problem it solves in the request/domain flow.
   - **Invariants / Gotchas:** Thread-safety, transaction boundaries, nullability, security constraints, or performance guarantees.
2. **Service-Layer & Domain Logic:**
   - Explain business rules (*why* a check or order of operations exists), state transitions, failure/compensation paths, and transaction isolation/locking choices.
3. **Cross-Cutting Platform Mechanics:**
   - Explain HTTP header contracts (`X-Correlation-Id`, `traceparent`), RFC 7807 `ProblemDetail` fields, CWE-113 sanitization regexes, servlet wrapper behavior, `try/finally` MDC cleanup, and Hibernate/Jackson/Spring Boot config flags.
4. **Comment Style:**
   - Comments explain **why** and **constraints/edge cases**, not **what** the next line syntactically does.
   - Keep formatting compatible with Spotless (`palantirJavaFormat`) and standard Javadoc (`/** ... */`) without broken HTML tags.

### Adaptation Loop
- Whenever the developer indicates mastery of a topic or asks for deeper explanations on a pattern, update `.ai/developer-profile.md` in the same branch so future docs stay calibrated.
