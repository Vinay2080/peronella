# ADR-006: Domain Pivot — Spot GPU Compute to Intraday Electricity (`MWh`)

- **Status:** Accepted
- **Date:** 2026-12-19

## Context
Peronella was initially framed as a continuous double-auction exchange for spot GPU-hour compute contracts (`H100-80G-US-EAST-1HR`). While working through matching and order-book business logic, two friction points surfaced:
1. **Hardware non-fungibility:** Real GPUs differ along multiple unmodeled dimensions (power/TDP limits, memory bus bit-width, interconnect topology such as SXM5/NVLink vs. PCIe, CPU/RAM ratio, and uptime SLA). Pooling heterogeneous servers inside one `marketSymbol` risks matching buyers with incompatible hardware, while filtering attributes inside `LimitOrderBook` breaks price-time FIFO invariants and fragments liquidity.
2. **Spec-based vs. price-time ordering:** Buyers often think in hardware requirements rather than price for a fixed SKU.

The underlying architecture — opaque `marketSymbol`, `long priceMicros`, integer `long quantity`, `BID` locking cash (`holdId != null`), `ASK` supplying capacity (`holdId == null`), single-writer partitioning, WAL + outbox, double-entry ledger, and CQRS market data — does **not** depend on GPUs.

## Options Considered
1. **Keep Spot GPU with explicit fungibility caveats:** Zero rename churn, but reviewers and the developer repeatedly encounter hardware-variance exceptions.
2. **Switch to Spot FX / Digital Assets (`EUR-USD`):** Zero physical exceptions, but **breaks** the clean `BID`/`ASK`/`holdId` mental model because both sides are money (sellers would also need escrow holds) and is a heavily overused portfolio theme.
3. **Switch to Intraday Wholesale Electricity (`PWR-BASE-ERCOT-1H`, whole `MWh`) — *Chosen*:**
   - **True physical fungibility:** `1 MWh` on the same grid zone and load profile is physically identical (no TDP, bus width, or hardware SKU mismatches).
   - **Exact mental-model preservation:** Buyers (`BID`, utilities/factories/data centers) lock cash (`holdId != null`); sellers (`ASK`, solar/wind/gas generators) list generation capacity (`holdId == null`).
   - **Natural continuous double auction:** Real intraday power markets (EPEX Spot, Nord Pool, PJM) operate as continuous double auctions with frequent volatility spikes that justify circuit breakers (`MarketHaltedV1`).
   - **Minimal scope:** Zero production-logic, schema, or API contract changes; only documentation, Javadocs, and test symbol literals update.

## Decision
Rebrand Peronella from **Spot GPU Compute Exchange** to **Intraday Electricity Exchange**, using:
- **Canonical `marketSymbol` format:** `PWR-<LOAD_PROFILE>-<GRID_ZONE>-<DURATION>` (e.g., `PWR-BASE-ERCOT-1H`).
- **Quantity unit:** Whole megawatt-hours (`MWh`, integer `long`), keeping `priceMicros` in micro-dollars per `MWh`.
- **Intentional simplifications (`docs/product-spec.md` §1.1):** Transmission congestion / nodal pricing (LMP), physical metering, gate-closure expiry, and imbalance settlement penalties remain out of Phases 1–4 (tracked in `docs/backlog.md`).

Historical ADRs (`ADR-004`, `ADR-005`) and completed task docs (`006`) remain untouched to preserve accurate decision history.

## Consequences
- Every active spec, glossary, guide, Javadoc, and unit test uses `PWR-BASE-ERCOT-1H` and `MWh` consistently.
- Zero changes to `LimitOrderBook`, `MatchCommand`, `MatchOutcome`, event record schemas, Flyway migrations, or ArchUnit rules.
- Future domain extensions (time-indexed delivery slots + gate-closure cutoff, nodal pricing/imbalance settlement) sit cleanly in `docs/backlog.md` (`BL-001`, `BL-003`).
