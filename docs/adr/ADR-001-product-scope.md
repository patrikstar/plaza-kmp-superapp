# ADR-001: Product domain & scope

- **Status:** Accepted (product direction, name, identifiers); MVP scope — Proposed, pending review; auth amended by
  [ADR-021](ADR-021-sign-in-email-password-otp.md) (see "Amendment 1"); one external read-only data API allowed by
  [ADR-023](ADR-023-exchange-rates-and-network-client.md) (see "Amendment 2")
- **Date:** 2026-12-09

## Context
The project is a KMP learning/reference codebase and a portfolio piece for recruiters. It must:
- cover as many areas of mobile development as possible (networking, persistence, security, platform APIs, background work, widgets, realtime, etc.);
- run locally with a single command, without third-party API keys;
- include a **local backend** (Ktor server) to develop and test against a real API;
- grow incrementally without rewrites.

Options considered: reading tracker (Open Library), vinyl collection (MusicBrainz), match tracker (table tennis/board games), IoT dashboard (ESP32), podcast player, workout log, flashcards, e-commerce, events, medication reminders, collaborative kanban, messenger.

## Decision
- Domain: **fintech**.
- Product name: **Plaza** — a square surrounded by "shops" (mini-apps); the metaphor matches the super-app shell.
  - Repository: `github.com/patrikstar/plaza-kmp-superapp`.
  - README tagline: "Plaza — a Kotlin Multiplatform super app sample: Android + iOS (Compose & SwiftUI) + Ktor backend".
  - Root Kotlin package: `io.github.patrikstar.plaza` (modules use sub-packages, e.g. `io.github.patrikstar.plaza.core.designsystem`).
  - Android `applicationId`: `io.github.patrikstar.plaza`.
  - iOS bundle ids (two targets must be installable side by side): `io.github.patrikstar.plaza.compose`, `io.github.patrikstar.plaza.swiftui`.
  - Rejected names due to clashes with known libraries/products: Orbit (Orbit MVI), Mosaic (Jake Wharton's library), Hive (Flutter DB), Pocket (Mozilla).
- Start with a **shared-expenses mini-app** (split bills within groups), then evolve the product into a **super app**: a shell hosting multiple finance mini-apps (personal budget, subscriptions, savings goals, simulated P2P/QR payments, loyalty cards, exchange rates, ...).
- All money movement is **simulated**; no real payment providers.
- Auth: passwordless one-time code to start (code printed to local server log), JWT access + per-device refresh tokens with rotation and server-side revocation. Session control (active sessions/devices, login history, new-login alerts, brute-force limits) is planned for the security stage; the session model must support it from day one.
- Backend: own **Ktor server** in the same repo (modular monolith mirroring mini-apps), sharing the API contract (DTOs, type-safe routes) with the clients via KMP `commonMain` modules. Data is seeded; no external data APIs are required. PostgreSQL via Docker (installed when the server stage starts).
- Targets: Android + iOS (Compose & SwiftUI variants) + **JVM for the server only**.

## Process
Incremental: system design first (one ADR per step), then the UI design system, then the first code (skeleton with design system + component catalog on all three UIs). Features come after.

## Roadmap (high level)
Long-term vision. The working plan and its order live in [`docs/ROADMAP.md`](../ROADMAP.md).

0. Foundation: modules, build-logic, design system, Ktor server + shared contract, CI.
1. Split MVP: sign-in (email + password + one-time code, Amendment 1), groups, expenses, balances, debt simplification, simulated settle-up, offline-first.
2. Security & receipts: session control, biometric lock, secure storage, receipt OCR, on-device AI categorization.
3. Wallet/budget: accounts, transactions, budgets, charts, CSV import, widgets.
4. Super-app shell: server-driven home, mini-app registry, feature flags, deep-link router.
5. More mini-apps: subscriptions, savings goals, QR P2P, loyalty cards (Wallet passes), live exchange rates.
6. Scale: binary size, build times, Play Feature Delivery, analytics.

## Consequences
- Modularization must be designed for a super app from day one (api/impl split per mini-app, shell, cross-feature navigation).
- Fintech-specific correctness concerns become first-class: money representation (minor units + ISO 4217 currency, no floating point), split rounding/remainder allocation, idempotent operations, offline sync conflicts.
- Security topics are in scope: biometric lock, secure storage, screenshot protection, certificate pinning (for non-local envs).
- iOS binary size and build times will grow with each mini-app — must be monitored.

## Amendment 1 (2026-12-19): sign-in with email, password and a one-time code
"Auth: passwordless one-time code" is replaced by email + password, then a one-time code as a second factor
([ADR-021](ADR-021-sign-in-email-password-otp.md)). JWT access + per-device refresh tokens with rotation and
revocation, and the session-control plans, are unchanged. Until the server exists, a local fake shows the code on
screen instead of printing it to the server log.

## Amendment 2 (2026-12-19): one external read-only data API
"No external data APIs" is relaxed for public, read-only data: the Exchange rates mini-app reads central-bank rates
from Frankfurter, which needs no key, so the app still runs with one command. The server (M6) may proxy it later.
Details: [ADR-023](ADR-023-exchange-rates-and-network-client.md).
