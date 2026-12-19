# Peronella Glossary (Quick Revision & Lookup)

Use this folder for **2-minute revision** before coding, reviewing PRs, or interviews.
Every term includes plain English, why it exists, and where it lives in the codebase.

## Files

| File | What Is Inside | When to Open |
| --- | --- | --- |
| [`business-and-trading.md`](./business-and-trading.md) | Intraday electricity exchange model, Buyer (`BID`) vs. Seller (`ASK`), `LIMIT` vs. `MARKET`, `Maker` vs. `Taker`, Priority, STP, Escrow, Circuit Breaker | When domain rules or order-matching behavior feel fuzzy |
| [`technical-and-architecture.md`](./technical-and-architecture.md) | Intrusive doubly-linked list, `TreeMap` + `HashMap`, Fixed-point `long`, Single-writer, WAL, Transactional Outbox, CQRS, Hexagonal, `V1` events | When code structure, performance, or concurrency logic feels fuzzy |

## 2-Minute Revision Checklist (Phase 1 Core)

1. Can you explain **`LIMIT` vs. `MARKET`** for **both** Buyer (`BID`) and Seller (`ASK`)?
2. Can you explain **Maker vs. Taker** and **whose price executes**?
3. Can you explain why `PriceLevelQueue` uses an **intrusive doubly-linked list** instead of an array?
4. Can you explain why **`long` micro-dollars** beat `float`/`double`?
5. Can you explain how **Single-Writer + WAL + Transactional Outbox** prevent race conditions and data loss?
