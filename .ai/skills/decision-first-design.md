# Skill: Decision-First Senior Design (Learn & Decide Before Coding)

> **Core Principle:** Our goal is **not only to ship features**, but to **learn and raise every stage to senior-engineer quality**. The AI agent proposes and analyzes options; **the developer makes the final design decisions**.

Before planning or writing code for any new feature, service, contract, refactor, or architectural step, you **MUST** pause and walk through these 4 steps with the developer:

## 1. Plain-English Stage Framing ("What Are We Doing?")
- State clearly in 2–4 bullets:
  - What problem this step solves in the Intraday Electricity Exchange (`docs/product-spec.md`).
  - Which module(s) and layer(s) (`domain/`, `application/`, `adapter/`, or feature slice) are involved.
  - How it connects to what is already built.

## 1.5 Business-Logic Red-Team (`the-fool` Premise Check)
- Before locking technical options on any new phase, domain model, or contract, ask **one quick `the-fool` business-premise question** (especially for real-world hardware/finance rules):
  - *"What real-world constraint or edge case did our spec simplify (for example: grid imbalance penalties, gate-closure expiry, partial/stale quotes during halts, or settlement timing), and does our current design stay compatible?"*
- If the gap belongs out of the active phase's scope, record it in [`docs/backlog.md`](../docs/backlog.md) instead of bloating the active sub-phase.

## 2. Decision Matrix (Present ALL Viable Options)
- Identify every meaningful technical, architectural, schema, API, concurrency, or trade-off decision for this step (do **not** silently pick defaults on non-trivial choices).
- For **each** decision, present:
  - **The question / choice** clearly framed.
  - **All viable options** (typically 2–4 real alternatives, including senior-level patterns and simpler alternatives).
  - **Pros, Cons & Gotchas** for each option (latency, failure modes, coupling, testability, operational complexity).
  - **Recommended option & why** (clearly marked as a recommendation, never forced).

## 3. Wait for Developer Choice
- Ask the developer to pick their preferred option for each decision (e.g., via `ask_question` or clear numbered choices) **before** locking the spec in `docs/tasks/<slug>.md` or writing implementation code.
- If the developer chooses a suboptimal or risky option, briefly explain the risk and confirm — or help refine it to senior-grade quality.
- Record major architectural, cross-cutting, concurrency, or contract choices as a formal ADR in `docs/decisions/00X-<slug>.md` (with Context, Options Considered, Decision, and Consequences) **and** record sub-phase implementation choices in `docs/tasks/<sub-phase>.md` (`## Locked Decisions & Implementation Notes`) so future sessions never lose why a pattern was chosen.

## 4. Elevate & Build
- Only after decisions are confirmed:
  1. Write/update the task spec (`docs/tasks/<slug>.md`) if the task spans `>1 service` or `>3 files` (`spec-before-code.md`).
  2. Implement cleanly with senior-level invariants, tests (`testing-strategy.md`), and adaptive comments/Javadocs (`developer-profile.md`).
  3. Continuously surface ways to make the current stage cleaner, safer, faster, or more observable.
