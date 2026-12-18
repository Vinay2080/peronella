# Adaptive Developer Documentation Profile

> **Purpose:** Persistent calibration guide read by AI agents alongside `.ai/skills/documentation-and-openapi.md`. It prevents noisy boilerplate comments on concepts the developer already knows while ensuring deep, reviewer-friendly Javadocs and inline explanations on tricky, cross-cutting, or unfamiliar areas.

## 1. Already Familiar — Keep Brief (Skip Boilerplate)
Do **not** write redundant comments explaining standard mechanics for these:
- Spring MVC routing (`@RestController`, `@RequestMapping`, `@GetMapping`/`@PostMapping`, `@PathVariable`, `@RequestParam`).
- Constructor-based dependency injection and standard Spring stereotypes (`@Service`, `@Repository`).
- Java `record` syntax, basic DTOs, and simple pass-through CRUD methods.
- Basic Swagger/OpenAPI setup concepts (keep annotations out of controllers, though).
- `OrderNode` / `PriceLevelQueue` pointer design, `V1` event versioning, Hexagonal layer rules, and `open-in-view: false` / `fail_on_pagination_over_collection_fetch` / `@NullMarked` config guards.

## Javadoc & Comment Style (Plain English)
- Write short, plain-English sentences instead of dense academic jargon.
- Add tiny concrete examples where helpful (for example: `$70` line, `5 -> 2` partial fill).
- Keep inline `{@link}`, `{@code}`, and HTML tags minimal so raw source comments stay easy to read in an editor.
- Still explain **why**, invariants, and edge cases clearly on tricky domain/service logic.

## 2. Explain Thoroughly — High-Signal Javadoc & Inline Comments
Write clear **why / invariants / edge-case / gotcha** comments and Javadocs whenever touching:
- **HTTP & Tracing Headers:** `X-Correlation-Id`, W3C `traceparent`/`tracestate`, header propagation across gateway/downstream clients, CWE-113 CRLF sanitization regexes, and `HttpServletRequestWrapper` immutability workarounds.
- **RFC 7807 `ProblemDetail` & Error Contracts:** `ProblemDetails` helper fields (`timestamp`, `errors`, `correlationId`), exception-to-HTTP-status mapping in `GlobalExceptionHandler`, and why internal exception messages are masked on `500`.
- **Servlet Filters & Thread-Local Lifecycle:** `OncePerRequestFilter`, `@Order(Ordered.HIGHEST_PRECEDENCE)`, `MDC.put(...)` paired with `try/finally { MDC.remove(...) }` (especially with virtual threads / pooled threads).
- **Service-Layer Domain Logic & Boundaries:** Business invariants, multi-step orchestration, `@Transactional` scope & rollback rules, AOP proxy self-invocation traps, idempotency, optimistic/pessimistic locking, and state transitions.
- **JPA / Hibernate / Jackson / Config Traps:** `open-in-view: false`, `fail_on_pagination_over_collection_fetch`, `proxyBeanMethods = false`, Jackson 3 (`tools.jackson`) `JsonMapperBuilderCustomizer`, and NullAway (`@NullMarked` / `@Nullable`).
- **Distributed Contracts & Events:** `DomainEvent` immutability, backward compatibility, and Outbox/messaging guarantees.

## 3. Adaptation Protocol (How This File Evolves)
Update this file in the current feature/chore branch whenever:
1. **Developer demonstrates mastery** (e.g., *"I understand ProblemDetail/MDC now"*): move the topic from **Section 2** to **Section 1**.
2. **Developer asks for clarity or new complexity enters** (e.g., asks how Outbox, Redis locking, or Kafka retries work): add the topic to **Section 2** with the specific invariants they want highlighted.

## Calibration Log
- **2026-12-06:** Initialized profile. Baseline skips basic RestController/constructor-DI boilerplate and prioritizes deep Javadoc/comments on headers, `ProblemDetails`, servlet/MDC filters, config traps, and service-layer domain logic.
- **2026-12-07:** Added Decision-First Senior Design collaboration rule (`.ai/skills/decision-first-design.md`): developer's core goal is learning and reaching senior-level quality at every stage; always explain the plan clearly, present all viable design options with trade-offs, and let the developer choose before locking specs or writing code.
- **2026-12-10:** Added Mandatory MCP-First Execution Protocol (`.ai/skills/execution-protocol.md`): enforces clean `main` baseline, JetBrains Air IDE MCP pre/post-edit inspection loops (`get_file_problems` + `lint_files`), modern Java 25 & Spring Boot 4.2 APIs (backed by ArchUnit bans), proportional testing, and profile-calibrated Javadocs across every change.
- **2026-12-15:** Added Plain-English Javadoc Style rule (short sentences, tiny concrete examples, minimal `{@link}`/`{@code}` noise) and promoted `007b` queue pointers, Hexagonal boundaries, `V1` event versioning, and JPA/NullAway config guards to Section 1.
- **2026-12-19:** Extended `.ai/skills/decision-first-design.md` with a mandatory `the-fool` **Business-Logic Premise Check** (red-teaming domain simplifications like GPU hardware fungibility alongside code invariants, parking deferred scope cleanly in `docs/backlog.md`).
