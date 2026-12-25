# ADR-004: Module map & build structure

- **Status:** Accepted (amended: per-feature contract modules, see "Amendment 1"; feature `database` modules,
  "Amendment 2", changed by ADR-027)
- **Date:** 2026-12-09
- **Amended by:** [ADR-047](ADR-047-accounts-transfers-and-money-in-chat.md): `accounts`, `transfers` and a thin `banking`; routes may live in
  `api`; Banking may use the `presentation` and `ui` of Accounts. [ADR-048](ADR-048-the-profile-apart-from-sign-in.md): `profile`

## Context
Plaza starts with one mini-app (Split) and grows into a super app (ADR-001). Layer rules from ADR-003 should be enforced by the compiler. Server and clients share `kernel` and contract modules (ADR-002).

## Decision
### Single Gradle build
Clients and server live in **one Gradle build** (one IDE window). Changing a DTO in a contract module recompiles both sides; API mismatches are compile errors. The server can be extracted into a composite/separate build later without rewrites.

### Layout
```
plaza-kmp-superapp/
├── build-logic/                 convention plugins
├── shared/
│   ├── kernel/                  pure money rules (android, ios, jvm)
│   └── contract/                COMMON API contract: Problem Details DTO, common error codes,
│                                pagination, ids (android, ios, jvm)
├── core/
│   ├── common/                  Outcome, client-only error codes, dispatchers, utils
│   ├── designsystem/            tokens + components (ADR-010)
│   ├── network/                 Ktor client, auth plugin, token refresh
│   ├── database/                DB setup, migrations
│   ├── datastore/               preferences
│   ├── presentation/            base MVI contract
│   ├── navigation/              Navigator, tabs, deep-link dispatcher, registration interfaces
│   └── testing/                 fakes, test utils
├── feature/                     platform features AND mini-apps, same structure
│   ├── auth/
│   ├── settings/
│   └── split/
│       ├── contract/            feature API contract: DTOs, routes, error codes (android, ios, jvm)
│       ├── api/                 public client surface: entry points, public nav routes,
│       │                        cross-feature interfaces
│       ├── domain/              models, repository interfaces, use cases
│       ├── data/                implementations
│       ├── presentation/        ViewModels, UiState, internal routes, nav facade (pure Kotlin)
│       └── ui/                  Compose screens + screen registrations
├── app/
│   ├── shell/                   super-app shell: tab host, mini-app registry
│   └── android/                 Android application, DI wiring
├── umbrella/
│   ├── shared/                  iOS framework for SwiftUI target (no Compose)
│   └── sharedCompose/           iOS framework for Compose target (shared + ui modules)
├── iosApp/                      Xcode project: targets PlazaCompose, PlazaSwiftUI
└── server/                      Ktor modular monolith
    ├── app/                     main, plugins, route registration, config
    ├── auth/
    └── split/                   routes → service (uses kernel) → repository
```

### Rules
- **Up to 6 modules per feature** (`contract / api / domain / data / presentation / ui`); create only those a feature actually needs (`contract` only if the feature talks to the server).
- Features depend on other features **only through `api`**.
- `contract` is used only by the feature's `data` module and by its server module (`server/split` → `feature/split/contract`). Never by presentation/UI.
- `domain`, `data`, `presentation`, `ui` of a feature are visible only to assemblers: `app/android`, `app/graph` (the shared Koin graph, ADR-007 Amendment 2), `app/shell` (where needed), `umbrella/*`, and to its own sibling modules per ADR-003 direction.
- **Mini-app vs feature** is defined by contract, not by folder: a mini-app registers a `MiniApp` entry (icon, title, entry point) in the shell via its `api`; a platform feature (auth, settings) does not.
- iOS frameworks `export()` only presentation modules and the models they expose; everything else is linked but not part of the Swift API (smaller headers, faster builds).
- Server modules mirror features (`server/split` ↔ `feature/split`) and use the same layering: routes → service → repository.

## Amendment 1 (2026-12-09): per-feature contract modules
Originally there was one `shared/contract`. Changed so that each feature owns its API contract and error codes (granularity requested for navigation and error codes, ADR-008/009). `shared/contract` keeps only cross-cutting pieces.

## Amendment 2 (2026-12-19): feature `database` modules
A feature that stores data in Room gets a 7th module, `database`: entities, DAOs and the `@Database` class, built on
the helpers in `core:database` (ADR-026). Only the feature's `data` module and the assemblers depend on it, so Room
types never reach domain or presentation. Changed by [ADR-027](ADR-027-one-app-database-and-split-on-room.md): the
`database` module keeps entities and DAOs only; the one `@Database` of the app is in `app:database`. The `api` module of Split (`SplitExpensesSource`) and of Exchange rates
(`ExchangeRateSource`) are the first ones a mini-app reads from another mini-app.

## Consequences
- Many modules (~6 per feature + core); convention plugins keep build scripts minimal. Watch configuration time; use Gradle configuration cache.
- Layer violations fail compilation.
- Android Studio indexes server code too (acceptable).
