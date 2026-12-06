# AI Skills Cheat Sheet

## 1. Peronella Project Skills (Auto-Applied via `AGENTS.md`)
| Skill | When to use |
| --- | --- |
| [`git-branch-workflow.md`](./skills/git-branch-workflow.md) | Every change (`feat/`, `fix/`, `chore/` branch → verify → merge) |
| [`spec-before-code.md`](./skills/spec-before-code.md) | Any task touching >1 service or >3 files (write spec in `docs/tasks/` first) |
| [`new-microservice.md`](./skills/new-microservice.md) | Spinning up a new service under `services/` |
| [`contract-change.md`](./skills/contract-change.md) | Editing shared DTOs, events, or errors in `libs/platform-contracts` |
| [`bug-fix-and-log.md`](./skills/bug-fix-and-log.md) | Fixing bugs: failing test first → fix → entry in `docs/bug-log.md` |

## 2. Global Development Skills (Merged by Stage)
| Stage | Skill to say / `/command` | What it does |
| --- | --- | --- |
| **Understand repo** | `/spec-miner` | Reverse-engineers undocumented code into specs & architecture docs |
| **Plan & challenge** | `/feature-forge` or `/brainstorming` → `/the-fool` | Turns rough ideas into specs, then stress-tests for blind spots |
| **Build safely** | `/using-git-worktrees`, `/test-driven-development`, `/secure-code-guardian` | Isolated branch worktrees, red-green TDD, OWASP/auth/SQL security checks |
| **Debug & test UI** | `/systematic-debugging`, `/debugging-code`, `/playwright-skill` | Root-cause tracing, live DAP breakpoints, or browser UI automation |
| **Review & ship** | `/code-reviewer`, `/gstack-review`, `/verification-before-completion` | Diff/PR review, bug scan, and proof before merging |

*(Full engineering suite `/gstack` routes automatically across planning, `/qa`, `/review`, and `/retro` if you say `/gstack`.)*

## 3. Output & Focus Modes
- `/i-have-adhd` — Short action-first steps, time estimates, no fluff (`"stop adhd mode"` to exit).
- `/caveman` (or `/ultracave`) — Ultra-terse replies to cut tokens (`"stop caveman"` to exit).

## 4. How to Activate
1. **Slash command:** Type `/skill-name` (e.g., `/the-fool` or `/code-reviewer`).
2. **Plain English:** Say what you need (e.g., *"Use feature-forge to spec an order service"*).
3. **Not sure?** Ask: *"Which skill should we use for this?"*
