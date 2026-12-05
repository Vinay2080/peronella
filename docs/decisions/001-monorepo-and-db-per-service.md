# ADR-001: Microservices Monorepo and Database-per-Service

- **Status:** Accepted
- **Date:** 2026-12-06

## Context
The Peronella backend needs independent deployable Spring Boot microservices (`api-gateway`, `sample-service`, and future domain services) while keeping shared contracts, build tooling, formatting, and AI engineering guardrails consistent across the platform.

## Decision
1. **Gradle Multi-Project Monorepo:**
   - Root `build.gradle.kts` manages shared Java 25 toolchain, Spring Boot `4.2.0` BOM, Spring Cloud `2026.0.0` (Paddington) BOM, and code quality plugins.
   - Shared cross-service contracts live strictly in `libs/platform-contracts` without persistence or business logic.
   - Each microservice resides under `services/<service-name>`.
2. **Database-per-Service:**
   - Every stateful service owns an isolated PostgreSQL database (initialized via `infra/postgres/init-databases.sql`) and its own Flyway migrations (`V*__*.sql`).
   - Services never query another service's database or share `@Entity` classes.

## Consequences
- Atomic cross-module contract updates and single-command CI verification are straightforward.
- Strong mechanical guardrails (ArchUnit + Spotless + Testcontainers) are required to prevent accidental coupling across service boundaries.
