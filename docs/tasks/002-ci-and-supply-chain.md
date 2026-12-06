# Task: CI Pipeline & Supply Chain Security (Phase 2)

## Goal
Automate build verification, secret scanning, dependency vulnerability scanning, and dependency updates on every push and pull request without changing runtime service code or database schemas.

## Affected Services & Contract Impact
- **Affected Modules:** Repository root CI/automation configs (`.github/`, `.gitleaks.toml`, `.trivyignore`, `gradlew` executable mode). No module code edits.
- **API / Route Changes:** None.
- **Contract / Event Impact:** None.
- **Database / Flyway Impact:** None.

## Implementation Plan
1. Ensure `./gradlew` has executable (`100755`) permissions in Git so Linux/macOS CI runners execute it reliably.
2. Add `.github/workflows/ci.yml` with three parallel jobs on PRs, `main` pushes, and weekly schedules:
   - `build-and-verify`: Java 25 (Temurin), Gradle setup/caching, `./gradlew check` (Spotless check, ArchUnit, unit tests, Testcontainers PostgreSQL, plus Error Prone/NullAway/SpotBugs once Phase 1 merges), and failure report artifact upload.
   - `secrets-scan`: full-history `gitleaks/gitleaks-action@v3` with `.gitleaks.toml`.
   - `vulnerability-scan`: SHA-pinned `aquasecurity/trivy-action` (`v0.36.0`) failing on fixable `HIGH`/`CRITICAL` CVEs with `.trivyignore`.
3. Add `.github/dependabot.yml` for weekly grouped Gradle, GitHub Actions, and Docker (`compose.yaml`) updates.
4. Add `.gitleaks.toml` extending default rules with narrow allowlists for local Compose/Postgres dev defaults and test fixtures.
5. Add `.trivyignore` documenting the expiring CVE waiver format.

## Verification Plan
- Validate formatting/pre-commit check locally: `.\gradlew.bat spotlessCheck`
- Validate workflow/YAML/TOML syntax locally and verify `git ls-files -s gradlew` shows `100755`.
- On GitHub push/PR: verify `build-and-verify`, `secrets-scan`, and `vulnerability-scan` jobs pass cleanly.
