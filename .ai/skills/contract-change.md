# Skill: Contract Change

Follow these rules whenever changing DTOs, error schemas, tracing constants, or `DomainEvent` records in `libs/platform-contracts` (or public REST APIs between services):

1. **Additive / Backward-Compatible First:**
   - Prefer adding optional fields or new event versions over renaming/removing fields or changing types.
   - If a breaking contract change is unavoidable, document the migration plan in `docs/tasks/` first (`spec-before-code.md`) and coordinate producers + consumers in the same branch or a two-phase rollout.
2. **Respect Library Purity:**
   - `libs/platform-contracts` may ONLY contain immutable contracts, Java `record`s/interfaces, `ProblemDetail` helpers, and header/MDC constants.
   - Never introduce `jakarta.persistence.*`, Spring Data repositories, `@Service`, or web controllers.
3. **Update Documentation:**
   - Update OpenAPI annotations/descriptions on affected controllers and `docs/architecture.md` if routes or event contracts change.
4. **Verify ALL Consumers:**
   - Changing `libs/platform-contracts` impacts the entire platform. Always run full monorepo verification (`.\gradlew.bat spotlessApply check`) across `libs/platform-contracts` and ALL services before committing/merging.
