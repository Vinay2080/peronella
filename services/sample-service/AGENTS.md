# sample-service — Service Guide

## Service Metadata
- **Module:** `:services:sample-service`
- **Base Package:** `db.peronella.sample`
- **Port:** `8081`
- **Owned Database:** `sample_db` (PostgreSQL 18, Flyway migrations in `src/main/resources/db/migration/`)

## Exposed Routes
- `GET /api/v1/sample/health`
- `/swagger-ui.html`, `/v3/api-docs`
- `/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness`, `/actuator/info`, `/actuator/metrics`, `/actuator/prometheus`, `/actuator/flyway`

## Dependencies
- `:libs:platform-contracts`
- `spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`
- `spring-boot-starter-flyway`, `flyway-database-postgresql`, `org.postgresql:postgresql`
- `spring-boot-starter-actuator`, `spring-boot-starter-opentelemetry`, `micrometer-registry-prometheus`
- `springdoc-openapi-starter-webmvc-ui:3.2.1`

## Scoped Verification Command
```powershell
.\gradlew.bat :services:sample-service:spotlessApply :services:sample-service:check
```
On macOS/Linux:
```bash
./gradlew :services:sample-service:spotlessApply :services:sample-service:check
```
