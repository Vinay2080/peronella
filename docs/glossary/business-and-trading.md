# Business & Trading Terminologies

Plain-English reference for how **Peronella** works as an intraday electricity exchange ([`docs/product-spec.md`](../product-spec.md)).

---

## 1. The Business Model (Double Auction, Not eBay)

- **Intraday Electricity Exchange:** Generators (solar/wind/gas plants) sell idle megawatt-hours (`MWh`, e.g., `PWR-BASE-ERCOT-1H`), and utilities, factories, or data centers buy them.
- **Continuous Double Auction:** Both sides submit prices at any time (no countdown timer). Whenever `buyerMaxPrice >= sellerMinPrice`, a trade executes immediately. Otherwise, unmatched limit orders wait in the order book.

---

## 2. Buyer (`BID`), Seller (`ASK`), `LIMIT`, and `MARKET`

Think of the choice as **Money (`LIMIT`) vs. Time (`MARKET`)**:

| Role | `LIMIT` (Price First — Patient) | `MARKET` (Speed First — Immediate) |
| --- | --- | --- |
| **Buyer (`BID`)** | *"Buy only at `$65` or cheaper."* Fills immediately if a seller is at `<= $65`; any leftover waits in the `$65` `BID` queue. | *"Buy right now at whatever sellers ask."* Sweeps cheapest `ASK` queues (`$70`, then `$75`) immediately; never waits in the book. |
| **Seller (`ASK`)** | *"Sell only at `$75` or higher."* Fills immediately if a buyer bids `>= $75`; any leftover waits in the `$75` `ASK` queue. | *"Sell right now at whatever buyers bid."* Sweeps highest `BID` queues (`$65`, then `$60`) immediately; never waits in the book. |

- **Rejected `MARKET` Order (`REJECTED_NO_LIQUIDITY`):** Returned when a `MARKET` order arrives and the opposite side of the book is completely empty.
- **Why users cancel instead of editing:** Editing price or increasing quantity while keeping an old queue slot would cheat FIFO order and break escrow cash locks (`holdId`). Users cancel the resting order (`DELETE /api/v1/orders/{orderId}`) and place a new one.

---

## 3. Maker vs. Taker (The Most Important Pair)

**Maker** and **Taker** depend on **timing**, NOT whether you are buying or selling:

| Term | Meaning | Who Can Be It? | Price Rule |
| --- | --- | --- | --- |
| **Maker** | Placed a `LIMIT` order earlier; it is **sitting and waiting** inside a `PriceLevelQueue` (it *makes* liquidity on the shelf). | Either a `BID` buyer or an `ASK` seller. | **Maker's price always executes.** |
| **Taker** | Sent an aggressive order **right now** (`MARKET` or crossing `LIMIT`) that immediately matches a waiting Maker (it *takes* liquidity off the shelf). | Either a `BID` buyer or an `ASK` seller. | Gets **price improvement** if Maker's price is better than Taker's limit. |

**Example:** Seller (Maker) is waiting at `$70`. Buyer (Taker) sends `BUY LIMIT $80`. Trade executes at **`$70`** (Maker's price), saving the buyer `$10`.

---

## 4. Order Book & Matching Rules

- **Order Book (`LimitOrderBook`):** Holds all waiting `LIMIT` orders for one `marketSymbol` — `BID` prices sorted highest-first, `ASK` prices sorted lowest-first.
- **Price Level (`PriceLevelQueue`):** One FIFO waiting line for **one exact price** (e.g., all resting sellers at `$70` stand in one line; all resting sellers at `$75` stand in a separate line).
- **Price-Time Priority:**
  1. **Price first:** Best price always matches first (cheapest `ASK` for a buyer; highest `BID` for a seller).
  2. **Time second (FIFO):** At the exact same price, the order that arrived earlier fills before later arrivals.
- **Crossed Book (Forbidden Invariant):** An invalid state where `bestBid >= bestAsk` (a buyer willing to pay `$80` and a seller asking `$70` sitting unmatched). Matching always runs until `bestBid < bestAsk`.
- **Self-Trade Prevention (`StpMode`):** Blocks an account (`accountId`) from trading with its own resting order on the opposite side:
  - `CANCEL_TAKER` — reject/stop the incoming order; keep the resting maker (default).
  - `CANCEL_MAKER` — remove the resting maker (and release its `holdId` if it held cash); keep matching the taker.
  - `CANCEL_BOTH` — cancel both orders.
- **Volatility Circuit Breaker (`MarketHaltedV1`):** Safety pause triggered when prices jump or crash too fast inside a short sliding window. Rejects new orders with `REJECTED_MARKET_HALTED` until `haltedUntil`.

---

## 5. Money, Escrow & Settlement (Phases 1–2)

- **Escrow Hold (`holdId`):** Cash reservation locked for a **Buyer (`BID`)** in `settlement-ledger-service` before the order enters the matching loop so the buyer cannot spend the same cash twice. Sellers (`ASK`) offer power generation capacity (`MWh`), not cash, so their `OrderNode.holdId()` is `null`.
- **Partial Fill vs. Fulfill:**
  - `PARTIALLY_FILLED` — part of the order traded; `remainingQuantity > 0` waits (if `LIMIT`) or cancels.
  - `FILLED` — `remainingQuantity == 0`; `OrderNode` detaches from the queue and leaves the order index.
- **Double-Entry Journal *(Phase 2)*:** Accounting rule where every money move writes balanced debit and credit rows (`sum(debits) == sum(credits)`).
