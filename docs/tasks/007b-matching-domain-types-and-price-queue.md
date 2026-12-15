# Sub-Phase 007b: Domain Value Types & O(1) `PriceLevelQueue`

- **Parent Phase:** [Phase 1 Overview](./007-phase1-matching-service.md)
- **Status:** `[x]` Complete — Verified (`spotlessApply` + `check`; awaiting sign-off)

## 1. What We Are Building (Pure Java `domain/`, Zero Spring/JPA)
- `OrderType.java` (`LIMIT`, `MARKET`)
- `StpMode.java` (`CANCEL_TAKER`, `CANCEL_MAKER`, `CANCEL_BOTH`)
- `OrderStatus.java` (`ACCEPTED`, `PARTIALLY_FILLED`, `FILLED`, `CANCELED`, `REJECTED_STP`, `REJECTED_NO_LIQUIDITY`, `REJECTED_MARKET_HALTED`)
- `OrderNode.java` (intrusive doubly-linked list node holding `orderId`, `accountId`, `holdId`, `side`, `priceMicros`, `originalQuantity`, `remainingQuantity`, `prev`, `next`, `ownerQueue`)
- `PriceLevelQueue.java` (FIFO queue at a single price level supporting `O(1)` `append`, `remove`, `peekHead`, `decrementHead`, and exact `totalQuantity`)
- **Unit Test:** `PriceLevelQueueTest.java`

## 2. Plain-English Explanation & Concepts Taught
- **Why an Intrusive Doubly-Linked List + `HashMap`?** Java's `LinkedList<T>` allocates wrapper `Node` objects and takes $O(N)$ to find and cancel an arbitrary order by ID. By storing `prev`/`next` pointers right on `OrderNode`, a `HashMap<UUID, OrderNode>` lets us jump straight to any resting order and unlink it from the middle of a price queue in **$O(1)$ time**.
- **Fixed-Point `long` Math:** Quantities and `priceMicros` (`$1.00 = 1_000_000`) use `long` with `Math.addExact`/`Math.subtractExact` so overflow fails loudly instead of wrapping silently.

## 3. Edge Cases to Think Through
- Unlinking the **only** node in a `PriceLevelQueue` (`head` and `tail` must both become `null`, `totalQuantity == 0`).
- Unlinking the **head**, **tail**, or **middle** node — `prev`/`next` links of neighbours stay consistent and `node.prev`/`node.next` are cleared so double-removal is impossible.
- Decrementing the head order to `0` auto-evicts it from `head`; decrementing more than `remainingQuantity` throws `IllegalArgumentException`.
- Adding a node that is already attached to a queue fails fast.

## 4. Verification & Sign-Off Gate
- Run: `.\gradlew.bat :services:matching-service:spotlessApply :services:matching-service:check`
- **Review Gate:** Walk through `OrderNode` pointer updates and `PriceLevelQueueTest` cases before moving to [`007c`](./007c-matching-limit-order-book.md).

## 5. Locked Decisions & Implementation Notes
- **Encapsulation (`OrderNode` + `PriceLevelQueue`):** Mutable fields on `OrderNode` (`remainingQuantity`, `prev`, `next`, `ownerQueue`) are `private`, with package-private link/decrement helpers (`attachAtTail`, `detach`, `decrementRemaining`). Following SpotBugs `EI_EXPOSE_REP`/`EI_EXPOSE_REP2` catches (`docs/bug-log.md`), `PriceLevelQueue` queue mutators and `peekHead()` are also package-private inside `db.peronella.matching.domain`, keeping mutable nodes strictly isolated from `application/` and `adapter/`.
- **Fail-Fast State Machine Transitions:** `append` on an already-attached node, `remove` on a detached/foreign node, or price/quantity violations throw `IllegalStateException`/`IllegalArgumentException`. `detach()` atomically clears `prev`, `next`, and `ownerQueue`.
- **Buyer vs Seller `holdId` & Overflow Guard:** Modelled as `@Nullable UUID holdId` on `OrderNode` (enforced by NullAway) because buyer `BID`s require a non-null escrow `holdId` while seller `ASK`s must have `null`; `OrderNode` also validates `priceMicros <= Long.MAX_VALUE / originalQuantity` at construction so matched trades cannot overflow `TradeExecutedV1`.
- **Auto-Eviction & Atomic Overflow Checks:** `decrementHead(fillQty)` uses `Math.subtractExact` and automatically unlinks `head` when `remainingQuantity == 0`. `append` computes `Math.addExact(totalQuantity, remaining)` and `Math.incrementExact(size)` *before* mutating any pointer (caught during Break-It review) and is verified against a 300-step randomized differential FIFO model in `PriceLevelQueueTest`.
