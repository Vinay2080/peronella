# Task Specifications

Create a specification file in `docs/tasks/<slug>.md` and obtain user approval before editing code whenever a task spans **more than 1 service** or **more than 3 files** (see `.ai/skills/spec-before-code.md`).

## Task Spec Template

```markdown
# Task: <Title>

## Goal
Clear, concise description of the feature or change.

## Affected Services & Contract Impact
- **Affected Modules:** e.g. `libs/platform-contracts`, `services/api-gateway`, `services/sample-service`
- **API / Route Changes:** New or modified endpoints, HTTP methods, status codes.
- **Contract / Event Impact:** Changes to `libs/platform-contracts` DTOs, `ProblemDetail` schemas, or `DomainEvent` records (backward compatibility notes).
- **Database / Flyway Impact:** New `V*__*.sql` migrations per owned database (never modify applied migrations).

## Implementation Plan
1. Step-by-step file changes.

## Verification Plan
- Scoped tests: `<commands>`
- Impacted consumer tests / full check: `<commands>`
```
