# ADR-003: Layers, dependency rules & models

- **Status:** Accepted
- **Date:** 2026-12-09

## Context
Shared KMP code serves three UIs (Android Compose, iOS Compose, iOS SwiftUI) and partly the server (ADR-002). We need clear layer boundaries without ceremony that bloats code and the Swift-exported API.

## Decision
### Layers
| Layer | Contains | May depend on |
|---|---|---|
| **UI** (Compose / SwiftUI) | Rendering, platform UX | presentation |
| **presentation** | ViewModels, `UiState`, intents, one-off effects; pure Kotlin (no Compose types) | domain, kernel |
| **domain** (client) | Models, repository interfaces, use cases | kernel |
| **data** | Repository implementations, Ktor client, DB, DataStore, mappers | domain, contract, kernel |
| **kernel** (shared with server) | Money, split allocation, balances, debt simplification; pure & deterministic | nothing (stdlib only) |
| **contract** (shared with server) | API DTOs, type-safe routes, error codes | serialization only |

Rules:
- presentation never sees data/contract; it talks to domain interfaces only.
- data is the only place where DTOs and DB entities meet.
- Dependency direction is enforced by module boundaries (ADR-004), not by convention only.

### Use cases — pragmatic
A use case exists **only if it contains logic**: combines several repositories, applies a kernel rule, or is reused across screens. ViewModels may call repository interfaces directly for pass-through operations. No "proxy" use cases.

Rationale: fewer empty classes, smaller Swift-exported surface, and an explicit, defensible rule (mirrors the official Android architecture guidance where the domain layer is optional).

### Models — three representations
- `XxxDto` (contract) — wire format, evolves with the API.
- `XxxEntity` (data) — storage format, evolves with DB schema/migrations.
- `Xxx` (domain) — what the app logic works with.
Mapping happens in data. UI state (`XxxUiState`) is a separate presentation model.

Kernel value types (e.g. `Money`) are **not** used inside the contract: the wire format uses primitives (`amountMinor: Long`, `currency: String` ISO 4217) and is mapped. This keeps refactoring of kernel types from silently changing the API.

## Consequences
- Some mapping boilerplate — accepted for fintech-grade evolvability.
- API or schema changes stay contained in data.
- Reviewers can reject pass-through use cases by pointing to this ADR.
