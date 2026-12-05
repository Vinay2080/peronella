# Peronella Backend — Agent Guide

## Tech Stack
- **Java 25 (LTS)**, **Spring Boot 4.2.0**, **Gradle (Kotlin DSL)**
- **Web:** `spring-boot-starter-webmvc` (Jackson 3 under `tools.jackson.*`, `JsonMapperBuilderCustomizer`)
- **Persistence:** Spring Data JPA (`hibernate.ddl-auto=validate`, `open-in-view=false`), PostgreSQL, Flyway (`src/main/resources/db/migration`)
- **API Docs & Errors:** `springdoc-openapi` 3.x (`/swagger-ui.html`, `/v3/api-docs`), RFC 7807 `ProblemDetail` via `GlobalExceptionHandler`
- **Observability:** Spring Boot Actuator (`/actuator/health`, `/actuator/info`, `/actuator/flyway`)

## Architecture & Guardrails
1. **Strict package-by-feature** under `src/main/java/db/peronella/<feature>/` (shared cross-cutting code only in `common/`).
2. **Enforced mechanically by `ArchitectureTest` (ArchUnit):**
   - Controllers (`..controller..` / `@RestController` / `@Controller`) must reside inside a feature package (`db.peronella.<feature>..`, never root or `common`).
   - Controllers must not depend directly on Repositories.
   - Controllers must not accept or return `@Entity` classes (use DTOs / Java `record`s).
   - Services must not depend on Controllers.
   - Constructor injection only — no field injection (`@Autowired`, `@Inject`, `@Resource` on fields).
3. **Code Formatting:** Spotless (`palantirJavaFormat`, unused import removal, trailing whitespace, newline at EOF).
4. **Testing:**
   - Web slice tests (`@WebMvcTest` in `org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest`)
   - Integration tests extend `BaseIntegrationTest` (uses Testcontainers `postgres:18-trixie` with `@ServiceConnection` and Flyway migrations).

## Verification Command
Run this single command before every commit (formats code, checks formatting, and runs unit, slice, architecture, and Testcontainers integration tests):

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
- Start PostgreSQL locally: `docker compose up -d`
- Run the application: `.\gradlew.bat bootRun`
