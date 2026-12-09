# matching-service — Service Guide

## Service Metadata
- **Module:** `:services:matching-service`
- **Base Package:** `db.peronella.matching`
- **Architecture:** Hexagonal (`domain/`, `application/`, `adapter/`)
- **Port:** `8082`
- **Owned Database:** `matching_db` (PostgreSQL 18, Flyway migrations in `src/main/resources/db/migration/`)

## Planned Exposed Routes (Sub-Phase 007g)
- `POST /api/v1/orders`
- `DELETE /api/v1/orders/{orderId}`
- `GET /api/v1/orders/{orderId}`
- `/swagger-ui.html`, `/v3/api-docs`
- `/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness`, `/actuator/info`, `/actuator/metrics`, `/actuator/prometheus`, `/actuator/flyway`

## Dependencies
- `:libs:platform-contracts`
- `spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`
- `spring-boot-starter-flyway`, `flyway-database-postgresql`, `org.postgresql:postgresql`
- `spring-boot-starter-actuator`, `spring-boot-starter-opentelemetry`, `micrometer-registry-prometheus`
- `springdoc-openapi-starter-webmvc-ui`

## Scoped Verification Command
```powershell
.\gradlew.bat :services:matching-service:spotlessApply :services:matching-service:check
```
On macOS/Linux:
```bash
./gradlew :services:matching-service:spotlessApply :services:matching-service:check
```
