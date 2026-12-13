# Task Specifications & Sub-Phase Workflow

> **North Star:** Every task and sub-phase aligns strictly with [`docs/product-spec.md`](../product-spec.md). Before planning or coding any change, follow [`.ai/skills/execution-protocol.md`](../../.ai/skills/execution-protocol.md), [`.ai/skills/decision-first-design.md`](../../.ai/skills/decision-first-design.md), and [`.ai/skills/spec-before-code.md`](../../.ai/skills/spec-before-code.md).

## 1. Sub-Phase Workflow (Sustainable Learning Pace)

We deliberately avoid implementing an entire service or dumping dozens of classes in one step.

1. **Master Phase Roadmap ([`000-phase-roadmap.md`](./000-phase-roadmap.md)):**
   - Lists every project phase in order, marking which phase is `ACTIVE`.
   - Future phases remain high-level until the active phase is signed off.
2. **File Sizing Rule:**
   - **Small / focused phases** (e.g., Phase 0) live in a single markdown file (`006-phase0-kafka-and-contracts.md`).
   - **Heavy / complex phases** (`matching-service`, `settlement-ledger-service`, `market-data-service`) are split into a short phase overview (`007-...md`) plus numbered sub-phase specs (`007a-...md`, `007b-...md`, etc.). If any spec grows hard to scan, split it further.
3. **Sub-Phase Scope (`2–4` Classes or 1 Tight Slice):**
   - Each sub-phase introduces only `2–4` production classes (or one tightly scoped slice) so you can read every line, reason about edge cases, and verify invariants independently.
4. **Learning & Review Gate (Mandatory Between Sub-Phases):**
   - Inspect the generated/modified code together.
   - Review the sub-phase edge cases and DSA/system-design concepts.
   - Run the scoped verification command (`spotlessApply` + `check`).
   - Log any bugs or non-trivial dev/Break-It pitfalls discovered in [`docs/bug-log.md`](../bug-log.md) (`.ai/skills/bug-fix-and-log.md`).
   - Record sub-phase choices and fixes in `## 5. Locked Decisions & Implementation Notes`, and promote major cross-cutting/phase decisions to [`docs/decisions/`](../decisions/001-monorepo-and-db-per-service.md).
   - Obtain **explicit developer sign-off** before starting the next sub-phase.

---

## 2. Sub-Phase Spec Template

```markdown
# Sub-Phase <ID>: <Title>

- **Parent Phase:** [Phase X](./00X-....md)
- **Status:** `[ ]` Not Started

## 1. What We Are Building (2–4 Classes)
- Exact list of files/classes to create or modify.

## 2. Plain-English Explanation & Concepts Taught
- What these classes do and which DSA / Hexagonal / concurrency invariant they prove.

## 3. Edge Cases to Think Through
- Bullet list of concrete edge cases and invariants.

## 4. Verification & Sign-Off Gate
- Tests to write + exact `./gradlew` command to run before moving to the next sub-phase.

## 5. Locked Decisions & Implementation Notes
- Sub-phase design choices locked with the developer, edge-case/Break-It fixes, and why they were built that way.
```

---

## 3. Standard Task Spec Template (Standalone Tasks >1 Service or >3 Files)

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
