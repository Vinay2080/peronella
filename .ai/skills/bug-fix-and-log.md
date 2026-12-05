# Skill: Bug Fix and Log

Follow this sequence for every bug fix:

1. **Create a Fix Branch:** Branch from `main` as `fix/<service>/<slug>` (per `git-branch-workflow.md`).
2. **Write a Failing Test First:**
   - Reproduce the bug in an integration test (`BaseIntegrationTest`) or `@WebMvcTest` before modifying production code.
   - Run the scoped test and confirm it fails for the expected reason.
3. **Apply the Minimal Fix:** Fix the root cause cleanly without unrelated refactors.
4. **Verify Green Tests:** Run the scoped service checks plus any impacted services (e.g., `:services:api-gateway:check`) and confirm all tests and formatting checks pass.
5. **Append to `docs/bug-log.md`:**
   - Add a structured entry using the template in `docs/bug-log.md` covering Date, Branch/Commit, Affected Service(s), Symptom, Root Cause, Contract/DB Impact, Fix, and Verification Test.
6. **Commit & Merge:** Commit using `fix(<scope>): <summary>` and merge to `main` following `git-branch-workflow.md`.
