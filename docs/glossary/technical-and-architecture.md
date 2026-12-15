# Technical & Architecture Terminologies

Plain-English reference for the data structures, concurrency rules, and Spring/Java patterns used in **Peronella** ([`docs/architecture.md`](../architecture.md)).

---

## 1. Data Structures (`domain/`)

- **Intrusive Doubly-Linked List (`OrderNode` + `PriceLevelQueue`):**
  - Instead of Java's `LinkedList<T>` (which allocates wrapper nodes and takes `O(N)` to cancel from the middle), `OrderNode` stores `prev`, `next`, and `ownerQueue` directly on itself.
  - Combined with `HashMap<UUID, OrderNode>`, cancelling any order anywhere in the line takes **`O(1)`**.
  - `PriceLevelQueue` tracks `head`, `tail`, `size`, and `totalQuantity` for one exact price.
- **Order Book Mental Model (`TreeMap` + `PriceLevelQueue` + `OrderNode` + `HashMap`):**
  - **`TreeMap<Long, PriceLevelQueue>` (Matching Point):** Keys are `priceMicros` (not `orderId`); picks **which price** matches next in `O(log P)` (`P` = active price levels).
  - **`PriceLevelQueue` (Waiting Line):** Holds all resting inputs at one exact price in FIFO order (`head`, `tail`, `size`, `totalQuantity`).
  - **`OrderNode` (What Gets Manipulated):** The actual order whose `remainingQuantity` shrinks on fills or whose `prev`/`next`/`ownerQueue` pointers unlink on cancels.
  - **`HashMap<UUID, OrderNode>` (Cancel Shortcut):** Maps `orderId` straight to its `OrderNode` in `O(1)` so cancels jump directly to `node.ownerQueue()` without searching `TreeMap`.
- **Circular Ring Buffer (`VolatilityCircuitBreaker`, Phase 3 candles):**
  - Fixed-size array that overwrites the oldest entry once full. Gives bounded memory and `O(1)` sliding-window tracking without shifting elements.
- **Fixed-Point Micros (`long priceMicros`):**
  - Money stored as integers (`$1.00 = 1_000_000`) instead of `float`/`double` so `0.1 + 0.2` binary rounding bugs never occur.
  - Uses `Math.addExact` / `Math.subtractExact` / `Math.multiplyExact` so numeric overflow crashes loudly instead of wrapping silently.

---

## 2. Concurrency & Consistency (`application/` & `adapter/`)

- **Single-Writer Partitioning (`MarketPartitionExecutor`):**
  - Each `marketSymbol` (e.g., `H100-80G-US-EAST-1HR`) runs on **one dedicated thread**.
  - Orders and cancels for that market run strictly one-by-one — preventing cancel-vs-fill races without internal locks, while different markets run in parallel.
- **Write-Ahead Log (`wal_entries`):**
  - Append-only Postgres table storing every deterministic command (`PlaceOrder`, `CancelOrder`, `market_seq`, `occurred_at`).
  - Rebuilt on startup (or if a DB transaction fails) so in-memory `LimitOrderBook` and Postgres always match byte-for-byte.
- **Transactional Outbox (`outbox_events`):**
  - Kafka events (`TradeExecutedV1`, `OrderBookDeltaV1`, `MarketHaltedV1`) are saved in the **exact same Postgres transaction** as `wal_entries`.
  - Guarantees no "saved in DB, lost on Kafka" split-brain. Relayed asynchronously to Kafka using `FOR UPDATE SKIP LOCKED` *(Phase 2)*.
- **CQRS (Command Query Responsibility Segregation):**
  - Separating the **write/matching engine** (`matching-service`) from the **read/live-stream view** (`market-data-service`) via Kafka events (`OrderBookDeltaV1`).
- **Sequence Number & Gap Detection *(Phase 3)*:**
  - Strictly increasing per-market counter (`1, 2, 3...`). Downstream readers detect missed Kafka deltas if a number of jumps and trigger a clean snapshot resync.
- **Dead-Letter Topic (`.DLT`) & `processed_events` *(Phase 2)*:**
  - `processed_events` stops duplicate Kafka messages from settling money twice. Broken/poison messages move to `.DLT` after bounded retries so healthy messages keep flowing.

---

## 3. Java, Visibility & Guardrails

- **Hexagonal Architecture (Ports & Adapters — `domain/`, `application/`, `adapter/`):**
  - **Core Idea:** Keep the business brain in the centre as pure Java, and plug databases, HTTP controllers, and external services onto the outside via interfaces (**Ports**) and implementations (**Adapters**).
  - **The 3 Layers (`matching-service`, `settlement-ledger-service`):**
    1. **`domain/` (The Brain — Pure Java):** `OrderNode`, `PriceLevelQueue`, `LimitOrderBook`, `VolatilityCircuitBreaker`. Zero Spring, zero JPA/SQL, zero HTTP, zero JSON libraries.
    2. **`application/` (Coordinator + Ports):** `MatchingApplicationService`, `MarketPartitionExecutor`, and **Port interfaces** (`WalPort`, `OutboxPort`, `EscrowPort`) describing *what* the core needs without knowing *how* it is stored or called.
    3. **`adapter/` (Outside Plugs):**
       - **Inbound (`adapter/in/web/`):** `OrderController` converts HTTP requests into `application/` calls.
       - **Outbound (`adapter/out/...`):** `PostgresWalAndOutboxAdapter` (JPA/Postgres) and `StubEscrowAdapter` (Phase 1 stub, swapped to HTTP `RestClient` in Phase 2) implement the `application/` port interfaces.
  - **Dependency Rule (Arrows Always Point Inward — Enforced by `ArchitectureTest`):**
    - `adapter/` → `application/` → `domain/`.
    - `domain/` never imports `application/`, `adapter/`, Spring, or JPA; `application/` never imports `adapter/` or `@Entity` classes.
  - **Why Here (vs. Vertical Slice):** Used for algorithmic/financial cores (`matching-service`, `settlement-ledger-service`) so core rules are fast-tested in plain Java and external adapters (like `StubEscrowAdapter` → `RestClient`) swap cleanly. Simpler read/CRUD services (`sample-service`, `market-data-service`) use **Vertical Slice** (`<feature>/` + `common/`) to avoid unnecessary port boilerplate.
- **`public` vs. `package-private` vs. `private`:**
  - `src/main/java` and `src/test/java` share the same runtime package name (`db.peronella.matching.domain`).
  - Keeping `OrderNode` mutable fields `private` and `PriceLevelQueue` mutators `package-private` lets unit tests and `LimitOrderBook` mutate queues safely while blocking `application/` and `adapter/` at compile time.
- **`@NullMarked` & NullAway:**
  - Every package marks non-null as the default; nullable values (like `OrderNode.holdId()` for `ASK` or `prev`/`next` at queue ends) must declare `@Nullable` and are checked at compile time.
- **Versioned Events (`V1` in `TradeExecutedV1`, `OrderBookDeltaV1`):**
  - Protects microservices and saved Kafka/outbox payloads when event fields evolve (`V1` stays readable while `V2` rolls out).
- **Flyway & Testcontainers (No H2):**
  - Flyway manages versioned SQL migrations (`V1__...sql`, `V2__...sql`; never edit an applied migration).
  - Integration tests run against real PostgreSQL and Kafka containers, never H2 mocks.
