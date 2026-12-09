# ADR-002: Source of truth & shared domain logic

- **Status:** Accepted
- **Date:** 2026-12-09

## Context
Plaza is a fintech app with offline support. Money rules (splitting, rounding, balances, debt simplification) must produce identical results everywhere. Options:
- **A. Server-only logic** — thin client, simple and safe, but offline UX is limited to "pending sync".
- **B. Shared domain logic** — the same pure Kotlin rules run on clients and the server; the client computes optimistically, the server confirms.
- **C. Local-first** — client is the source of truth, server only syncs. Risky for money (conflicts, diverging balances).

## Decision
**Option B.**
- The **server is authoritative**: it re-validates and recomputes every command and returns the canonical state. Clients replace their optimistic state with the server's result.
- Money rules live in a **pure shared module** ("domain kernel") used by both the KMP clients and the Ktor server:
  - only Kotlin stdlib (+ small pure libs like kotlinx-datetime if needed); no IO, no Ktor, no DB, no coroutines, no platform code;
  - deterministic: same input → same output on JVM/Android/iOS;
  - heavily unit- and property-tested.
- Client writes go through a **pending-operations queue**; each operation carries an **idempotency key** so retries after timeouts never duplicate data.
- Conflict policy: **server wins**; the client shows the reconciled result (and, where relevant, tells the user what changed).

## Consequences
- Offline: users see correct balances immediately; confirmation comes on sync.
- One implementation of rounding/allocation → client and server cannot disagree for the same app version.
- **Version skew:** older app versions in the wild run older rules. Rule changes must be backward compatible, or versioned (e.g. rules version in the API contract) — the server result always wins.
- The kernel must stay small and dependency-free to avoid bloating the iOS framework and the server.
