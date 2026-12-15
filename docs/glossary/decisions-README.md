# Peronella Glossary — Plain-English Decision Guides

> **Why this file is separate from [`README.md`](./README.md):** [`README.md`](./README.md) holds quick definitions of trading and engineering terms. As Peronella grows, **why** we made each low-level design decision is organized here in **top-level phase/sub-phase folders** (e.g., `007c/`) with one focused file per decision.

## Quick Plain-English Mini Key (Code Names in Brackets)
1. **Buy request (`BID`):** Buyer says *"I want 5 GPUs for up to $2.00 each."*
2. **Sell offer (`ASK`):** Seller says *"I will rent out 5 GPUs for at least $2.00 each."*
3. **Waiting on the shelf (`resting`):** A request nobody matched yet, sitting on the shop's active whiteboard (`LimitOrderBook` / `orderIndex` in RAM).
4. **Completed (`FILLED`):** All 5 requested GPUs found a partner (`5 out of 5` done), so we erase that note from the active whiteboard (`orderIndex`).
5. **Counter ticket (`marketSeq`):** Turn number (`10, 11, 12...`) given to each incoming request as it reaches the matching counter.

## Sub-Phase Folders

| Phase / Sub-Phase | Topic | Folder & Index |
| --- | --- | --- |
| **`007c`** | `LimitOrderBook` — Matching Engine Core & Event Sequencing | [`007c/README.md`](./007c/README.md) |
