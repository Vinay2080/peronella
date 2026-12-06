# Skill: New Microservice Checklist

Follow these steps whenever adding a new microservice under `services/<service-name>/`:

1. **Register Module:** Add `"services:<service-name>"` to root `settings.gradle.kts`.
2. **Assign Port & Catalog Entry:** Assign the next available port (starting after `8081`) and add the service to `docs/architecture.md` (Service Catalog table).
3. **Isolated Database:**
   - Add `CREATE DATABASE <service>_db;` and privileges to `infra/postgres/init-databases.sql`.
   - Configure `services/<service-name>/src/main/resources/application.yaml` with its own datasource, `spring.jpa.hibernate.ddl-auto=validate`, `spring.jpa.open-in-view=false`, Flyway enabled, Actuator, and OpenTelemetry tracing (`management.opentelemetry.tracing.export.otlp.endpoint`).
   - Add baseline `src/main/resources/db/migration/V1__init.sql`.
4. **Gateway Route:** Register `/api/v1/<resource>/**` in `services/api-gateway/src/main/resources/application.yaml` and add/update a gateway routing test.
5. **Service Scaffolding & Local Docs:**
   - Use strict package-by-feature under `db.peronella.<service>/` (`common/`, feature slices).
   - Keep `@RestController` classes free of OpenAPI annotations: put Swagger docs on `<Feature>Api` interfaces, `@Schema` on DTOs, and global `ProblemDetail`/`X-Correlation-Id` schemas in `OpenApiConfig` (see `documentation-and-openapi.md`).
   - Create `services/<service-name>/AGENTS.md` documenting port, DB, routes, dependencies, and scoped test command.
6. **Guardrails:** Copy baseline `BaseIntegrationTest` (Testcontainers `@ServiceConnection`) and `ArchitectureTest` (ArchUnit rules) from `services/sample-service`.
7. **Verify:** Run full monorepo verification (`.\gradlew.bat spotlessApply check`) before merging.
