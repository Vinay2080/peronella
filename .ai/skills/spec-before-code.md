# Skill: Spec Before Code

Whenever a task spans **more than 1 service** or **more than 3 files**, you MUST write a spec before editing production code:

1. **Create a Spec:** Add `docs/tasks/<slug>.md` using the template in `docs/tasks/README.md`.
2. **Document Impact:** Explicitly fill out:
   - Affected modules (`libs/platform-contracts`, services)
   - API / Gateway route changes
   - Contract / `DomainEvent` / `ProblemDetail` impact
   - Database / Flyway migration impact
   - Verification commands
3. **Get User Approval:** Present the spec to the user and obtain explicit approval before implementing code changes.
4. **Execute & Verify:** Follow `git-branch-workflow.md` (and `contract-change.md` if applicable) and keep the task spec updated if scope shifts.
