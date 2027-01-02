# Plaza

[![Checks](https://github.com/patrikstar/plaza-kmp-superapp/actions/workflows/checks.yml/badge.svg?branch=main)](https://github.com/patrikstar/plaza-kmp-superapp/actions/workflows/checks.yml)

**Plaza — a Kotlin Multiplatform super app sample: Android + iOS (Compose & SwiftUI) on one Kotlin core.**

> 🚧 Work in progress. The project is built incrementally; every architectural decision is documented in [`docs/adr`](docs/adr).

Plaza is a fintech super app: a shell ("the plaza") hosting mini-apps. It starts with **Split** — shared expenses within groups — and grows into budgets, subscriptions, savings goals and more. All money movement is simulated.

## Screenshots

The same screens in two native UIs: Jetpack Compose on Android and SwiftUI on iOS. The ViewModels, navigation state,
domain and data below them are shared Kotlin. The data comes from the built-in demo ("View demo" on the first screen),
which needs no account or server.

| | Accounts | Cards, dark theme | Split | Budget | Chat | Exchange rates |
|---|:---:|:---:|:---:|:---:|:---:|:---:|
| **Android** | <a href="docs/screenshots/android/accounts.webp"><img src="docs/screenshots/android/accounts.webp" width="140" alt="Accounts on Android"></a> | <a href="docs/screenshots/android/card-dark.webp"><img src="docs/screenshots/android/card-dark.webp" width="140" alt="Cards, dark theme on Android"></a> | <a href="docs/screenshots/android/split.webp"><img src="docs/screenshots/android/split.webp" width="140" alt="Split on Android"></a> | <a href="docs/screenshots/android/budget.webp"><img src="docs/screenshots/android/budget.webp" width="140" alt="Budget on Android"></a> | <a href="docs/screenshots/android/chat.webp"><img src="docs/screenshots/android/chat.webp" width="140" alt="Chat on Android"></a> | <a href="docs/screenshots/android/rates.webp"><img src="docs/screenshots/android/rates.webp" width="140" alt="Exchange rates on Android"></a> |
| **iOS** | <a href="docs/screenshots/ios/accounts.webp"><img src="docs/screenshots/ios/accounts.webp" width="140" alt="Accounts on iOS"></a> | <a href="docs/screenshots/ios/card-dark.webp"><img src="docs/screenshots/ios/card-dark.webp" width="140" alt="Cards, dark theme on iOS"></a> | <a href="docs/screenshots/ios/split.webp"><img src="docs/screenshots/ios/split.webp" width="140" alt="Split on iOS"></a> | <a href="docs/screenshots/ios/budget.webp"><img src="docs/screenshots/ios/budget.webp" width="140" alt="Budget on iOS"></a> | <a href="docs/screenshots/ios/chat.webp"><img src="docs/screenshots/ios/chat.webp" width="140" alt="Chat on iOS"></a> | <a href="docs/screenshots/ios/rates.webp"><img src="docs/screenshots/ios/rates.webp" width="140" alt="Exchange rates on iOS"></a> |

## Why this project

A reference codebase that demonstrates modern, production-grade approaches to mobile architecture, UI/UX and tooling — and explains *why* each choice was made.

## Highlights

- **One shared Kotlin core, three UIs** — Android (Compose), iOS (Compose Multiplatform) and iOS (native SwiftUI) on top of the same presentation layer (MVI ViewModels, shared navigation state).
- **Layered modules with enforced boundaries** — `kernel` → domain → data / presentation → UI, assembled only in the apps; layer rules are architecture tests (Konsist), the Koin graph is validated at compile time.
- **Design tokens as code** — W3C Design Tokens (DTCG) JSON → generated Compose theme + SwiftUI asset catalog, with automated contrast checks.
- **Tooling** — Gradle convention plugins, a screen generator (`./gradlew newScreen`), ktlint + Android Lint in CI, per-environment build numbers.

## Status

| Area | Done | Planned |
|---|---|---|
| Sign-in | An intro with a demo that needs no server or account; registration and sign-in with email + password, then a one-time code by email, through the server; account deletion; the session with its tokens is kept in an encrypted file, refreshed by itself, and works offline; an app lock with an own PIN and biometrics (Android), and "Are you still here?" after 10 minutes without activity | Password reset, Face ID and Touch ID |
| Split | Groups and members, expenses with equal / exact / shares / percent splits, balances, "who pays whom", simulated settle up with payment history; kept on the server, works offline: changes wait in an outbox and are sent in order, only what is new is fetched; people join a group by an email invitation or a QR code, everybody edits, the owner removes | The same in SwiftUI ([catch-up](docs/ROADMAP.md#swiftui-catch-up)) |
| Budget | Categories with monthly limits, expenses, a month donut drawn on Compose Canvas; my shares of Split expenses moved in (converted at today's rate); stored in Room 3 (one app database with Split) | Migrations from the first release ([M2](docs/ROADMAP.md#m2-persistence-and-offline-first)) |
| Banking | Three modules: accounts with cards, transfers, and the main screen over them. Accounts in several currencies with balances from a ledger, any number of virtual cards for each with a masked number, freeze and a flip to show the details, paged history (Paging 3) with filters and search by text, period and amount range, transfers between own accounts with conversion and an idempotency key; payments to other people by IBAN or card, at once inside Plaza, with a pending status and refunds for other banks, and a code by email for large amounts; savings accounts with interest every month; the money is on the server, the history readable offline and back after a new sign-in; Split debts paid through Banking; card payments imported into Budget; a card payment or a payment to a person split with a group in Split | Biometric unlock for card details, screenshot protection |
| Chat | Direct chats between accounts, people added by email or met in the marketplace; live over a WebSocket, with "typing…" and read marks; messages go out through an outbox that works offline and survives a restart; quoted replies, edits, deletion and reactions; paged messages, unread counts, a badge on its tab; money sent, asked for, paid, declined or taken back right in a direct chat, with its status in the message; everything comes back after a new sign-in | Split group chats once Split syncs, push notifications ([M6](docs/ROADMAP.md#m6-backend-and-networking)) |
| Marketplace | Things sold between people: listings with up to 8 photos from the system’s picker, made smaller and without the place on the device; a paged feed that opens offline, search in any language with filters; my listings; writing to the seller, who doesn’t learn an email from it; buying with the money held until the buyer has the thing, with deadlines and refunds; meeting the seller, or a simulated delivery to a parcel locker, followed live | Disputes, favourites ([ADR-050](docs/adr/ADR-050-marketplace.md)) |
| Loans | An application with the monthly payment and the total cost before it is sent; the bank answers by itself: approved, less than asked for as an offer to accept or decline, or rejected with the reason; equal monthly payments taken from the account, the schedule, what is overdue, paying what is due or everything early; readable offline | Reminders with push notifications ([ADR-055](docs/adr/ADR-055-savings-and-loans.md)) |
| Subscriptions | What is paid for again and again: a catalogue of 54 services with their icons, or anything by hand; the next payments first, totals for a month and a year in the default currency; the bank pays on the day from a chosen card, and tries again if it can't; a number on the icon for what is due today or tomorrow or has failed; kept on the server and readable offline | Reminders ([ADR-052](docs/adr/ADR-052-subscriptions.md)) |
| Tickets | Tickets with a seat for trains and, on Android and iOS-Compose, for the cinema: a search by cities and day, or films with posters drawn by the app and their showings; the plan of a carriage or a hall with zoom, drawn on Canvas, or the same seats as a list, other people taking them live; up to 4 seats held for 10 minutes, paid from a card, returned in full until the train leaves or the film begins; my tickets with their QR codes open offline; the trains, films and other people are simulated | Concerts; the cinema in SwiftUI ([ADR-056](docs/adr/ADR-056-tickets.md)) |
| Clients | Android; iOS with native SwiftUI on the same shared core; iOS-Compose builds from the same Compose UI | New features ship on Android first, iOS-SwiftUI follows |
| Super app | Tabs for Banking, Chat, the account and Settings; the mini-apps as icons under the accounts, from a shared `MiniApp` registry; Exchange rates: central-bank rates over Ktor with a converter (decimal math, half-even rounding) and an in-memory cache; Settings (theme, English / Ukrainian at runtime, default currency) stored in a Protocol Buffers DataStore | Deep links ([M3](docs/ROADMAP.md#m3-super-app-shell-and-a-second-mini-app)) |
| Architecture | Module map, MVI base, type-safe navigation with sheets, `Outcome` + error codes | Persistence and offline-first ([M2](docs/ROADMAP.md#m2-persistence-and-offline-first)) |
| Backend | Ktor server with PostgreSQL: registration and sign-in with a code by email, JWT with rotating refresh tokens, account deletion; Chat over REST and a WebSocket; accounts on a ledger; transfers, payments and requests for money between people, codes by email; tests on a real database | Sync of the other mini-apps, sharing the API contract and money rules with the apps ([M6](docs/ROADMAP.md#m6-backend-and-networking)) |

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
| [019](docs/adr/ADR-019-unequal-splits-and-allocation.md) | Unequal splits & deterministic money allocation |
| [020](docs/adr/ADR-020-split-groups-members-balances.md) | Split groups, members, balances & settlements |
| [021](docs/adr/ADR-021-sign-in-email-password-otp.md) | Sign-in with email, password & a one-time code |
| [022](docs/adr/ADR-022-super-app-home-and-mini-app-registry.md) | Super-app Home & the mini-app registry |
| [023](docs/adr/ADR-023-exchange-rates-and-network-client.md) | Exchange rates mini-app & the first network client |
| [024](docs/adr/ADR-024-lock-free-in-memory-state.md) | Lock-free in-memory state |
| [025](docs/adr/ADR-025-settings-and-typed-datastore.md) | Settings & the typed DataStore |
| [026](docs/adr/ADR-026-budget-and-room-database.md) | Budget mini-app & the Room database |
| [027](docs/adr/ADR-027-one-app-database-and-split-on-room.md) | One app database, and Split on Room |
| [028](docs/adr/ADR-028-session-on-the-device.md) | The sign-in session on the device |
| [029](docs/adr/ADR-029-banking-ledger-cards-and-paging.md) | Banking mini-app: a ledger, cards, paged history |
| [030](docs/adr/ADR-030-banking-payments-to-other-people.md) | Banking payments to other people, Split debts paid through Banking |
| [031](docs/adr/ADR-031-chat-outbox-and-simulated-people.md) | Chat mini-app: an outbox, simulated people, Split group chats |
| [032](docs/adr/ADR-032-server-foundation.md) | Server foundation: Ktor, PostgreSQL, Exposed |
| [033](docs/adr/ADR-033-accounts-and-sessions.md) | Accounts, sign-in and sessions on the server |
| [034](docs/adr/ADR-034-app-session-with-the-server.md) | The app's session with the server |
| [035](docs/adr/ADR-035-chat-between-accounts.md) | Chat between real accounts: WebSocket signals, versions, adding by email |
| [036](docs/adr/ADR-036-banking-on-the-server.md) | Banking on the server: accounts, payments between people, sync by version |
| [037](docs/adr/ADR-037-identity-check-and-first-account.md) | Identity check (KYC) and the first account |
| [038](docs/adr/ADR-038-bank-products-on-one-ledger.md) | Bank products (deposits, loans, credit cards) on one ledger |
| [039](docs/adr/ADR-039-identity-check-photos.md) | Photos in the identity check |
| [040](docs/adr/ADR-040-intro-sign-up-and-demo.md) | The intro, a longer sign-up and a demo |
| [041](docs/adr/ADR-041-banking-is-the-main-screen.md) | Banking is the main screen |
| [042](docs/adr/ADR-042-app-lock.md) | Inactivity, and an app lock with a PIN and biometrics |
| [043](docs/adr/ADR-043-password-reset.md) | Password reset: a code by email, then a new password |
| [044](docs/adr/ADR-044-country-of-residence.md) | Country of residence: currency, phone numbers, changing the profile |
| [045](docs/adr/ADR-045-tabs-and-account-page.md) | Tabs at the bottom and the account page |
| [046](docs/adr/ADR-046-closing-an-account.md) | Closing an empty account: its history stays, its cards close with it |
| [047](docs/adr/ADR-047-accounts-transfers-and-money-in-chat.md) | Accounts and transfers as modules of their own, money in a chat |
| [048](docs/adr/ADR-048-the-profile-apart-from-sign-in.md) | The user’s profile as a feature of its own, apart from sign-in and from bank accounts |
| [049](docs/adr/ADR-049-android-ui-and-screenshot-tests.md) | Android UI tests on Robolectric, screenshots of every preview |
| [050](docs/adr/ADR-050-marketplace.md) | A marketplace between people: listings, photos, writing to the seller, held money |
| [051](docs/adr/ADR-051-simulated-delivery.md) | A simulated delivery service: parcel lockers, parcels that move by themselves |
| [052](docs/adr/ADR-052-subscriptions.md) | Subscriptions: a catalogue with real icons, totals, paying from a card |
| [053](docs/adr/ADR-053-split-sync-and-invitations.md) | Split on the server: shared groups with an owner, the last change wins, invitations by email and QR code |
| [054](docs/adr/ADR-054-bank-payments-in-split.md) | A bank payment becomes a Split expense: a filled-in form, one payment is one expense |
| [055](docs/adr/ADR-055-savings-and-loans.md) | Savings with monthly interest; loans by application, their schedule and what is overdue |
| [056](docs/adr/ADR-056-tickets.md) | Tickets: seats on a plan from the server, held for 10 minutes, paid by card; trains, then the cinema |

## Getting started

Requirements: JDK 17+ (Android Studio's bundled JBR works), Android Studio with Android SDK 37; for iOS a Mac with
Xcode 27 (see [`docs/ios-setup.md`](docs/ios-setup.md)).

```sh
./gradlew :app:android:installDebug                  # build and install the Android app
./gradlew assembleDebug testAndroidHostTest jvmTest  # Android build + all shared tests on the JVM
./gradlew :app:android:testDebugUnitTest             # main flows through the real app, no emulator
./gradlew :tests:screenshots:verifyRoborazziDebug    # screenshots of every @Preview
./gradlew ktlintCheck :app:android:lintDebug         # code style (ktlint) + Android Lint, as in CI
./gradlew iosSimulatorArm64Test                      # shared tests on the iOS simulator
```

iOS: open `iosApp/Plaza/Plaza.xcodeproj`, pick the `PlazaCompose` (or `PlazaSwiftUI`) scheme and run. Xcode builds
the Kotlin framework through Gradle in a build phase.

The app signs in through the server. Run it: `docker compose up -d`, then `./gradlew :server:app:run`; step by step in
[`docs/guides/run-server.md`](docs/guides/run-server.md).

New screens: [`docs/guides/new-screen.md`](docs/guides/new-screen.md). CI: [`docs/ci.md`](docs/ci.md).

## License

[Apache License 2.0](LICENSE)
