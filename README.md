# Plaza

[![Checks](https://github.com/patrikstar/plaza-kmp-superapp/actions/workflows/checks.yml/badge.svg?branch=main)](https://github.com/patrikstar/plaza-kmp-superapp/actions/workflows/checks.yml)

**Plaza — a Kotlin Multiplatform super app sample: Android + iOS (Compose & SwiftUI) + Ktor backend.**

> 🚧 Work in progress. The project is built incrementally; every architectural decision is documented in [`docs/adr`](docs/adr).

Plaza is a fintech super app: a shell ("the plaza") hosting mini-apps. It starts with **Split** — shared expenses within groups — and grows into budgets, subscriptions, savings goals and more. All money movement is simulated.

## Why this project

A reference codebase that demonstrates modern, production-grade approaches to mobile architecture, UI/UX and tooling — and explains *why* each choice was made.

## Highlights

- **One shared Kotlin core, three UIs** — Android (Compose), iOS (Compose Multiplatform) and iOS (native SwiftUI) on top of the same presentation layer.
- **Full-stack Kotlin** — a Ktor server in the same build shares the API contract and the money rules (`kernel`) with the apps.
- **Super-app architecture** — feature modules with `api`/`impl` boundaries, mini-app registry, feature-owned navigation.
- **Design tokens as code** — W3C Design Tokens (DTCG) JSON → generated Compose theme + SwiftUI asset catalog, with automated contrast checks.

## Roadmap

What is done and what comes next: [`docs/ROADMAP.md`](docs/ROADMAP.md).

## Architecture decisions

| ADR | Topic |
|---|---|
| [001](docs/adr/ADR-001-product-scope.md) | Product domain & scope |
| [002](docs/adr/ADR-002-source-of-truth-shared-domain.md) | Source of truth & shared domain logic |
| [003](docs/adr/ADR-003-layers-and-models.md) | Layers, dependency rules & models |
| [004](docs/adr/ADR-004-module-map.md) | Module map & build structure |
| [005](docs/adr/ADR-005-presentation-contract.md) | Presentation contract (MVI) |
| [006](docs/adr/ADR-006-swift-interop.md) | Kotlin ↔ Swift interop |
| [007](docs/adr/ADR-007-dependency-injection.md) | Dependency injection |
| [008](docs/adr/ADR-008-navigation.md) | Navigation |
| [009](docs/adr/ADR-009-error-handling.md) | Error handling & error codes |
| [010](docs/adr/ADR-010-design-system.md) | Design system |
| [011](docs/adr/ADR-011-repository-and-tooling.md) | Repository & tooling |
| [012](docs/adr/ADR-012-ios-project-and-kotlin-integration.md) | iOS project & Kotlin framework integration |
| [013](docs/adr/ADR-013-app-icon-and-launch-screen.md) | App icon & launch screen |
| [014](docs/adr/ADR-014-continuous-integration.md) | Continuous integration |
| [015](docs/adr/ADR-015-versioning.md) | Versioning (version & build numbers) |
| [016](docs/adr/ADR-016-navigation-first-step.md) | Navigation, first step (single back stack) |
| [017](docs/adr/ADR-017-screen-template-and-ui-patterns.md) | Screen template & shared UI patterns |
| [018](docs/adr/ADR-018-modal-routes-and-add-expense.md) | Modal routes (sheets) & Add expense |

## Getting started

_Coming with the first runnable build._

## License

[Apache License 2.0](LICENSE)
