# Skill: Spec Before Code

Before designing or writing code for any non-trivial change, follow [`decision-first-design.md`](./decision-first-design.md) first so the developer understands the goal and chooses among all viable design options.

Whenever a task spans **more than 1 service** or **more than 3 files**, you MUST also write a spec before editing production code:

1. **Present Options & Lock Decisions:** Complete [`decision-first-design.md`](./decision-first-design.md) so every architectural, contract, and schema decision is explicitly chosen by the developer.
2. **Create a Spec:** Add `docs/tasks/<slug>.md` using the template in `docs/tasks/README.md`.
3. **Document Impact:** Explicitly fill out:
   - Affected modules (`libs/platform-contracts`, services)
   - API / Gateway route changes
   - Contract / `DomainEvent` / `ProblemDetail` impact
   - Database / Flyway migration impact
   - Verification commands
4. **Get User Approval:** Present the spec to the user and obtain explicit approval before implementing code changes.
5. **Execute & Verify:** Follow `git-branch-workflow.md` (and `contract-change.md` if applicable) and keep the task spec updated if scope shifts.
