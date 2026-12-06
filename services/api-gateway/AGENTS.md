# api-gateway — Service Guide

## Service Metadata
- **Module:** `:services:api-gateway`
- **Base Package:** `db.peronella.gateway`
- **Port:** `8080`
- **Owned Database:** None (stateless edge router)

## Exposed Routes
- `/api/v1/sample/**` -> `${SAMPLE_SERVICE_URL:http://localhost:8081}` (`sample-service`)
- `/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness`, `/actuator/info`, `/actuator/metrics`, `/actuator/prometheus`

## Dependencies
- `:libs:platform-contracts`
- `spring-cloud-starter-gateway-server-webmvc` (Spring Cloud 2026.0.0)
- `spring-boot-starter-actuator`
- `spring-boot-starter-opentelemetry`
- `micrometer-registry-prometheus`

## Scoped Verification Command
```powershell
.\gradlew.bat :services:api-gateway:spotlessApply :services:api-gateway:check
```
On macOS/Linux:
```bash
./gradlew :services:api-gateway:spotlessApply :services:api-gateway:check
```
