# AI Skills Cheat Sheet

## 1. Peronella Project Skills (Auto-Applied via `AGENTS.md`)
| Skill | When to use |
| --- | --- |
| [`execution-protocol.md`](./skills/execution-protocol.md) | **Every change (Hard Gate):** 8-step MCP-first loop, pre/post-edit JetBrains inspection, Java 25 & Spring Boot 4.2 standards |
| [`git-branch-workflow.md`](./skills/git-branch-workflow.md) | Every change (`feat/`, `fix/`, `chore/` branch → verify → merge) |
| [`decision-first-design.md`](./skills/decision-first-design.md) | **Before every plan or code change:** explain goal, present all design options & trade-offs, let developer decide |
| [`spec-before-code.md`](./skills/spec-before-code.md) | Any task touching >1 service or >3 files (write spec in `docs/tasks/` first) |
| [`new-microservice.md`](./skills/new-microservice.md) | Spinning up a new service under `services/` |
| [`contract-change.md`](./skills/contract-change.md) | Editing shared DTOs, events, or errors in `libs/platform-contracts` |
| [`bug-fix-and-log.md`](./skills/bug-fix-and-log.md) | Fixing bugs: failing test first → fix → entry in `docs/bug-log.md` |
| [`testing-strategy.md`](./skills/testing-strategy.md) | Every feature/service: required Unit, Slice, Testcontainers, ArchUnit & Contract tests |
| [`documentation-and-openapi.md`](./skills/documentation-and-openapi.md) | Every API, service, filter, or contract: skinny-controller OpenAPI (`*Api` + `OpenApiConfig`) & adaptive Javadoc/comments |
| [`developer-profile.md`](./developer-profile.md) | Persistent adaptive profile controlling what Javadocs/comments skip vs. explain in depth |

## 2. Global Dev Skill Packs (`~/.agents/skills/`)

### Superpowers (15 skills — structured dev workflow)
- **Brainstorm & plan:** `/using-superpowers`, `/brainstorming`, `/writing-plans`, `/writing-skills`
- **Execute & isolate:** `/using-git-worktrees`, `/executing-plans`, `/subagent-driven-development`, `/dispatching-parallel-agents`
- **Debug, TDD & finish:** `/test-driven-development`, `/systematic-debugging`, `/requesting-code-review`, `/receiving-code-review`, `/verification-before-completion`, `/finishing-a-development-branch`, `/diagnosing-superpowers`

### gstack (70 skills — full engineering team workflows)
- **Router (use when unsure):** `/gstack` (auto-picks the right gstack skill)
- **Plan & challenge:** `/office-hours`, `/spec`, `/plan-ceo-review`, `/plan-eng-review`, `/plan-design-review`, `/plan-devex-review`, `/autoplan`, `/gstack-plan`
- **Review & quality:** `/review`, `/gstack-review`, `/build-check`, `/health`, `/test-audit`, `/deslop-shared-libs`, `/codex`
- **Browser, design & QA:** `/browse`, `/qa`, `/qa-only`, `/design-consultation`, `/design-review`, `/design-html`, `/design-motion`, `/design-shotgun`, `/scrape`
- **Safety, ship & ops:** `/careful`, `/freeze`, `/unfreeze`, `/guard`, `/gstack-ship`, `/land-and-deploy`, `/document-generate`, `/document-release`, `/retro`, `/context-save`, `/context-restore`, `/learn` *(plus iOS/Cloud/GBrain helpers)*

### Caveman (22 skills — token savings & focused execution)
- **Terse output modes:** `/caveman`, `/ultracave` (`/caveman ultra`), `/megacave` (`/caveman wenyan`), `/caveman-help`, `/caveman-stats`
- **Git, review & context:** `/caveman-commit`, `/caveman-review`, `/caveman-compress`, `/caveman-explore`, `/cavecrew`, `/caveman-learn`
- **Scoped build & fix:** `/investigate-first`, `/lean-build`, `/surgical-patch`, `/safe-refactor`, `/migration`, `/verify-and-stop` *(plus Caveman Cloud setup/spend tools)*

### Focus Mode (1 skill)
- `/i-have-adhd` — Short action-first steps, concrete time estimates, one next action (`"stop adhd mode"` to exit)

### Dev Specialists (7 added skills)
- **Understand & spec:** `/spec-miner` (reverse-engineer undocumented code), `/feature-forge` (specs + EARS acceptance criteria)
- **Challenge:** `/the-fool` (devil's advocate, pre-mortem, red-team)
- **Security & review:** `/secure-code-guardian` (OWASP, auth, SQL/input safety), `/code-reviewer` (diff bugs, N+1, architecture)
- **Debug & UI test:** `/debugging-code` (live DAP breakpoints/stack), `/playwright-skill` (browser flow automation)

## 3. How to Activate
1. **Slash command:** Type `/skill-name` (e.g., `/gstack`, `/the-fool`, `/caveman`, `/i-have-adhd`).
2. **Plain English:** Say what you need (e.g., *"Use superpowers TDD and systematic-debugging"* or *"Run code-reviewer"*).
3. **Not sure?** Ask: *"Which skill should we use for this?"*
