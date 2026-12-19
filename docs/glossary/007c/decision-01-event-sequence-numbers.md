# `007c` Decision 1: Event Sequence Numbers (`sequenceNumber` vs `marketSeq`)

- **Sub-Phase:** [`007c` (`LimitOrderBook`)](../../tasks/007c-matching-limit-order-book.md)
- **Related Contracts:** [`TradeExecutedV1.java`](../../../libs/platform-contracts/src/main/java/db/peronella/contracts/event/TradeExecutedV1.java), [`OrderBookDeltaV1.java`](../../../libs/platform-contracts/src/main/java/db/peronella/contracts/event/OrderBookDeltaV1.java), [`product-spec.md` §4.3](../../product-spec.md)

---

## 1. The Problem in Everyday Terms (No Kafka Jargon)

Imagine running a **power dispatch counter** with **two separate output trays**:

1. Generator A lists **5 MWh @ $2**.
2. Generator B lists **5 MWh @ $3**.
3. **One buyer (`Customer #3`)** walks up and says: **"Buy 8 MWh!"**

That **single customer request** causes **4 separate actions**, producing **4 paper slips** dropped into **2 different trays**:

- **Money Tray (`TradeExecutedV1`, for settlement accounting):**
  - *"Buyer bought 5 MWh from Generator A @ $2"*
  - *"Buyer bought 3 MWh from Generator B @ $3"*
- **TV Board Tray (`OrderBookDeltaV1`, for the public live "what's left for sale" screen):**
  - *"$2 shelf now has 0 MWh left"*
  - *"$3 shelf now has 2 MWh left"*

*(Kafka is simply the durable conveyor belt carrying slips from the counter to the accountant and the TV Board worker while the counter keeps serving the next customer.)*

---

## 2. Why Do These Slips Need Page Numbers (`sequenceNumber`)?

Across any real network or conveyor belt, **a slip can arrive late, be delivered twice, or fall off the belt**.

Two failures happen if slips have no numbers:
1. **Stale Overwrites (Wrong Order):** If *"$2 shelf has 0 left"* reaches the TV Board first and *"$2 shelf has 5 left"* arrives second after a hiccup, the screen overwrites `0` with `5` and lies to buyers.
2. **Silent Missing Updates (Gaps):** If *"$2 shelf has 0 left"* is dropped completely, the TV Board stays stuck on `5` forever unless the worker has a way to notice: *"Hey, Page 3 is missing — stop trusting my screen and request a fresh full snapshot!"*

Stamping sequential numbers (`1, 2, 3, 4...`) solves both: the TV Board worker only applies updates in order and immediately spots any jump (`2 -> 4`).

---

## 3. Comparing the Three Options

| Option | How Numbering Works on the Example Above | What the TV Board Tray Sees | Verdict |
| --- | --- | --- | --- |
| **1. Reuse `cmd.marketSeq()`** | Stamp Customer #3's ID (`3`) on all 4 slips | `1, 2, 3, 3` | **Broken.** Two updates share `#3`, so dropping one slip still looks like `#3` arrived. |
| **2. Single Shared Counter (`nextEventSequence++`)** | One stamp pad across both trays (`1..6`) | `1, 2, 4, 6` *(3 & 5 went to Money Tray)* | **Tricky.** The TV Board worker only opens the TV Tray and sees `2 -> 4`, making valid traffic look like a missing message unless both trays are read together. |
| **3. Two Separate Per-Stream Counters *(Modified Option A — Preferred)*** | Money Tray has `nextTradeSequence` (`1, 2...`); TV Board Tray has `nextDeltaSequence` (`1, 2, 3, 4...`) | `1, 2, 3, 4` *(strictly contiguous)* | **Cleanest.** Each downstream service reads its own tray and sees `1, 2, 3...` with zero false gap alarms. |

### Why Separate Counters Still Work With Deterministic IDs (Decision #2)
Because Decision #2 derives `eventId` from `marketSymbol + ":" + marketSeq + ":" + seq + ":" + kind` (where `kind` is `"TRADE"` vs `"DELTA"`), `TradeExecutedV1(..., seq=1)` and `OrderBookDeltaV1(..., seq=1)` still produce completely distinct UUIDs.

---

## 4. How It Is Approached in `LimitOrderBook`
- Keep two plain `long` fields starting at `1L` inside `LimitOrderBook` (`nextTradeSequence`, `nextDeltaSequence`).
- Whenever a match produces a `TradeExecutedV1`, stamp `nextTradeSequence++`.
- Whenever a price level's total quantity changes, stamp `nextDeltaSequence++` into `OrderBookDeltaV1`.
- **Zero DB sequence column needed:** During crash recovery (`007h`), replaying saved WAL commands (`marketSeq = 1, 2, 3...`) in order deterministically reproduces the exact same `nextTradeSequence` and `nextDeltaSequence` values.
