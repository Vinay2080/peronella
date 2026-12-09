# Sub-Phase 007g: Thin Web API (`OrderApi`, `OrderController`), OpenAPI & Gateway Route

- **Parent Phase:** [Phase 1 Overview](./007-phase1-matching-service.md)
- **Status:** `[ ]` Not Started

## 1. What We Are Building (Web Adapter + Gateway Route)
- **Shared Service Web Plumbing (`adapter/in/web/` or `common/`):**
  - `CorrelationIdMdcFilter`, `GlobalExceptionHandler` (maps domain/not-found/conflict/halted exceptions to RFC 7807 `ProblemDetail`), `JacksonConfig`, `OpenApiConfig` (global `ProblemDetail` + `X-Correlation-Id`)
- **Order HTTP Slice (`adapter/in/web/`):**
  - `OrderApi.java` (Swagger `@Tag`, `@Operation`, `@ApiResponse` annotations live here)
  - `OrderController.java` (`POST /api/v1/orders`, `DELETE /api/v1/orders/{orderId}`, `GET /api/v1/orders/{orderId}` — zero OpenAPI imports, `@Valid @RequestBody`)
  - Immutable request/response DTO records (`PlaceOrderRequest`, `OrderResponse`, `CancelOrderResponse`) with `@Schema` + Bean Validation
- **API Gateway (`services/api-gateway`):**
  - Add `/api/v1/orders/**` -> `${MATCHING_SERVICE_URL:http://localhost:8082}` route in `services/api-gateway/src/main/resources/application.yaml`
- **Tests:**
  - `OrderControllerTest.java` (`@WebMvcTest` validation, RFC 7807 `400`/`404`/`409` paths)
  - `MatchingIntegrationTest.java` (HTTP end-to-end, `wal_entries` + `outbox_events` persistence, Actuator probes, Prometheus, `/v3/api-docs`, `X-Correlation-Id`)
  - Update `ApiGatewayRoutingTest.java` for `/api/v1/orders/**`

## 2. Plain-English Explanation & Concepts Taught
- **Skinny Controllers:** `OrderController` contains zero Swagger annotations and zero business/JPA logic; `OrderApi` owns OpenAPI contracts, and `OpenApiConfig` attaches `ProblemDetail` + `X-Correlation-Id` globally.
- **Deterministic HTTP Semantics:** Placing an order returns immediate fill/resting status; canceling an already-filled order returns `409 Conflict` `ProblemDetail` rather than silently succeeding; a halted market returns `503 Service Unavailable` / `409` with `ProblemDetail`.

## 3. Edge Cases to Think Through
- Invalid DTO input (`priceMicros <= 0`, missing `priceMicros` on `LIMIT` order, blank `marketSymbol`) returns `400` RFC 7807 `ProblemDetail` with field `errors` map + `correlationId`.
- Unknown `orderId` on `GET`/`DELETE` returns `404` `ProblemDetail`.
- Gateway forwards `X-Correlation-Id` and W3C `traceparent` cleanly to `/api/v1/orders/**`.

## 4. Verification & Sign-Off Gate
- Run:
  - `.\gradlew.bat :services:matching-service:spotlessApply :services:matching-service:check`
  - `.\gradlew.bat :services:api-gateway:spotlessApply :services:api-gateway:check`
- **Review Gate:** Inspect `/v3/api-docs` and Gateway routing test before the final proof gate [`007h`](./007h-matching-crash-concurrency-and-signoff.md).
