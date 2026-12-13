# Skill: Bug Fix and Log

Follow this sequence for every bug fix (`fix/` branch), **and** log non-trivial bugs or recurring pitfalls discovered during feature work / Break-It passes in `docs/bug-log.md`:

1. **Create a Fix Branch:** Branch from `main` as `fix/<service>/<slug>` (per `git-branch-workflow.md`) for standalone bug fixes; when caught mid-feature, add a failing regression test before fixing.
2. **Write a Failing Test First:**
   - Reproduce the bug in a unit test, `@WebMvcTest`, or `BaseIntegrationTest` before modifying production code.
   - Run the scoped test and confirm it fails for the expected reason.
3. **Apply the Minimal Fix:** Fix the root cause cleanly without unrelated refactors.
4. **Verify Green Tests:** Run the scoped service checks plus any impacted services (e.g., `:services:api-gateway:check`) and confirm all tests and formatting checks pass.
5. **Append to `docs/bug-log.md`:**
   - Use the **Post-Merge / `fix/` Bug Template** for bug-fix branches, or the **Dev-Caught Issue / Recurring Pitfall Template** for static-analysis, Docker, ArchUnit, concurrency, or Break-It catches so future sessions don't repeat them.
6. **Commit & Merge:** Commit using `fix(<scope>): <summary>` (or alongside the active sub-phase) and merge to `main` following `git-branch-workflow.md`.
