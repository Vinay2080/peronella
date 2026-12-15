# Skill: Git Branch Workflow

Follow this workflow for every change in the repository.

## 1. Branching Rules
- **Docs-Only Fast Path (`docs/**`, `*.md`, `.ai/**` with zero code, SQL, YAML, Gradle, or CI changes):** Edit directly on `main` without Gradle/MCP/TDD checks; at commit time, branch `chore/docs/<slug>`, commit with `docs(<scope>): ...`, `--no-ff` merge into `main`, and delete the branch.
- **Comments/Javadoc-Only Fast Path (`*.java` edits changing ONLY `//` or `/** ... */` comments):** Edit directly on `main` skipping Docker/Testcontainers `:check`, verify `<= 400` lines per touched `.java` file (otherwise branch and refactor with full `:check`), run `:<module>:spotlessApply :<module>:compileJava :<module>:compileTestJava`, then branch `chore/<module>/<slug>` at commit time, commit, `--no-ff` merge into `main`, and delete the branch.
- For all code, config, schema, or build changes, never commit directly to `main`. Create a branch from up-to-date `main`:
  - `feat/<service>/<slug>` — new feature in a service (e.g., `feat/order/create-order`)
  - `fix/<service>/<slug>` — bug fix in a service (e.g., `fix/sample-service/add-health-timestamp`)
  - `chore/<scope>/<slug>` — platform, build, docs, or tooling work (e.g., `chore/platform/add-guardrails`)

## 2. Commits (Conventional Commits with Scope)
Use Conventional Commits including the affected module/scope:
- `feat(sample-service): add order summary endpoint`
- `fix(sample-service): include utc timestamp in health response`
- `chore(platform): add spotless and archunit guardrails`
- `docs(architecture): register new billing service`

## 3. Verification Before Merging
1. Run scoped verification for the modified module and any impacted downstream/upstream services (e.g., `:services:api-gateway:check` when routes change, or all consumers when `libs/platform-contracts` changes).
2. Run full-repo verification before merging to `main`:
   - Windows: `.\gradlew.bat spotlessApply check`
   - macOS/Linux: `./gradlew spotlessApply check`
3. Never skip tests (`-x test`) or bypass Spotless/ArchUnit checks.

## 4. Merge & Clean-up
1. Switch to `main`: `git checkout main`
2. Merge the feature/fix branch: `git merge --no-ff <branch-name>`
3. Delete the merged branch: `git branch -d <branch-name>`
