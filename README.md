# Peronella Microservices Platform

Spring Boot (`4.2.0`) & Spring Cloud (`2026.0.0`) microservices monorepo targeting Java 25 (LTS) and Gradle (Kotlin DSL).

## Structure
- `libs/platform-contracts` — Shared immutable contracts (`ProblemDetails`, `TracingHeaders`, `DomainEvent`)
- `services/api-gateway` — Spring Cloud Gateway Server Web MVC (`:8080`)
- `services/sample-service` — Sample vertical-slice microservice (`:8081`, database `sample_db`)
- `infra/postgres/init-databases.sql` & `compose.yaml` — PostgreSQL 18 (DB-per-service) + Grafana OTel LGTM (`:3000`, `:4318`)
- `docs/` — Service catalog, ADRs, bug log, and task specs
- `.ai/skills/` — AI engineering workflow checklists
- `.githooks/` — Shared Git safety hooks

## Local Setup

### 1. Enable Repository Git Hooks (Required Once per Clone)
```bash
git config core.hooksPath .githooks
```
On Windows (PowerShell or Git Bash):
```powershell
git config core.hooksPath .githooks
```
The `.githooks/pre-commit` hook prevents direct commits to `main` and runs `spotlessCheck` before every commit.

### 2. Start Local Infrastructure
```bash
docker compose up -d
```

### 3. Run Services
```powershell
.\gradlew.bat :services:sample-service:bootRun
.\gradlew.bat :services:api-gateway:bootRun
```
Verify via API Gateway:
```bash
curl http://localhost:8080/api/v1/sample/health
```

## Verification Commands
- Full monorepo (format + check all modules):
  - Windows: `.\gradlew.bat spotlessApply check`
  - macOS/Linux: `./gradlew spotlessApply check`
- Scoped module check:
  - Windows: `.\gradlew.bat :services:sample-service:spotlessApply :services:sample-service:check`
  - macOS/Linux: `./gradlew :services:sample-service:spotlessApply :services:sample-service:check`
- Non-mutating check (CI):
  - `./gradlew check`
