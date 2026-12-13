# ADR-003: Gradle Convention Plugins, Version Ca   talogue & Static Quality Gates

- **Status:** Accepted
- **Date:** 2026-12-06 (updated 2026-12-10)

## Context
As `peronella` grew beyond initial starter modules, duplicating Gradle configuration or using legacy `subprojects {}` / script `apply` blocks risked configuration coupling, stale build caches, and inconsistent compiler/static-analysis checks across Java 25 microservices (`api-gateway`, `sample-service`, `matching-service`) and `libs/platform-contracts`.

We also needed automated mechanical enforcement for Java 25 idioms, NullAway (`@NullMarked`), Spotless formatting (`palantirJavaFormat`), SpotBugs + FindSecBugs, and Spring Boot 4.2 / Framework 7 API boundaries rather than relying on manual code review alone.

## Options Considered
1. **Gradle `build-logic/` Precompiled Convention Plugins + `gradle/libs.versions.toml` *(Chosen)***
   - `peronella.java-conventions`: Configures Java 25 toolchain, Spring Boot `4.2.0` + Spring Cloud `2026.0.0` BOM imports, `jspecify` + ErrorProne + NullAway (`onlyNullMarked = true`, `jspecifyMode = true`, `error()`), Spotless (`palantirJavaFormat`, `removeUnusedImports`, `formatAnnotations`), SpotBugs (`Effort.MAX`, `Confidence.MEDIUM`, FindSecBugs), and JUnit 6 UTC timezone execution.
   - `peronella.spring-boot-service`: Layers `org.springframework.boot` onto `peronella.java-conventions`.
2. **Root `build.gradle.kts` `subprojects {}` Cross-Project Configuration *(Rejected)***
   - Breaks Gradle project isolation / configuration cache compatibility and mixes plain library rules with Spring Boot app plugins.

## Decision
1. Centralize all plugin and dependency versions in `gradle/libs.versions.toml` and share build conventions strictly via `build-logic/` (`peronella.java-conventions`, `peronella.spring-boot-service`).
2. Enforce static checks on every `check` run: Spotless formatting, ErrorProne + NullAway compile errors on main code, SpotBugs + FindSecBugs (`spotbugsMain`), and per-module `ArchUnit` rules (banning `org.springframework.lang.*`, Jackson 2 `databind`/`core`/`datatype`, `javax.*`, `RestTemplate`, `TestRestTemplate`, `@MockBean`/`@SpyBean`, `Date`/`Calendar`, field injection, `@Configuration(proxyBeanMethods = true)`, and `@Entity` leaks).
3. Exclude `EI_EXPOSE_REP`/`EI_EXPOSE_REP2` in `config/spotbugs/spotbugs-exclude.xml` **only** for Spring singleton components (`*Controller`, `*Service`, `*Filter`, `*Config`, `*GlobalExceptionHandler`)—keep `EI_EXPOSE_REP` active on `domain/` classes to force strict encapsulation.

## Consequences & Implementation Notes
- Clean builds after structural Gradle changes require `.\gradlew.bat clean spotlessApply check` so old bytecode outputs don't linger across convention changes.
- Keeping SpotBugs strict on `domain/` caught premature `public` exposure of mutable `OrderNode` references on `PriceLevelQueue`, driving stronger package-private encapsulation in Sub-Phase `007b`.
