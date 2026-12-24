# Plaza roadmap

> Updated 2026-12-21. Ordering: "portfolio slice first" (a complete, demoable app before the backend).
> Long-term vision and product scope: [ADR-001](adr/ADR-001-product-scope.md). This file is the
> working plan: what is done, what is next, in which order.

## How to use this file

- Milestones run top to bottom; inside a milestone the order is a suggestion.
- One item ≈ one PR (or a small series). Since 2026-12-18 features ship Android-first: iOS-Compose
  shares the Compose UI and must keep building; iOS-SwiftUI is deferred and caught up later on the same
  shared core (temporary relaxation of ADR-011 feature parity).
- Status: `[ ]` todo, `[~]` in progress, `[x]` done (link the PR). Decisions that need an ADR are
  marked **ADR**.
- When an item is done, tick it here in the same PR. When the plan changes, edit this file in a
  `docs:` PR and say why in the commit.

## Done so far

- Foundation: module map, convention plugins, Koin + SKIE, MVI base (`MviViewModel`, overlays,
  `launchWithLoading`, `collectInViewModelScope`), use case base classes.
- Design system: tokens as code, shared components, screen template, `./gradlew newScreen`.
- Navigation: type-safe routes, single back stack, `ModalRoute` sheets (ADR-016, ADR-018).
- Split (in-memory): groups, group details, add expense (equal split).
- CI: Checks (iOS with `ios-checks` label), on-demand and post-merge builds, build numbers per
  environment (ADR-014, ADR-015).
- Review 2026-12-13: H1, H2, M1, M2, M3, M5, L1, L3, L7 fixed; M6 dropped.

---

## M0. Hygiene (short)

- [x] AGENTS.md per module (#26).
- [x] README tells the truth: "Status" section (done vs planned), "Getting started"; highlights
      list only what exists. Screenshots later (M5).
- [x] Review M4: the three assemblers stop copying each other: `app:graph` with one `plazaModule`
      (start route + all modules) and shared iOS `AppInfo` (ADR-007 Amendment 2).
- [x] Review L6: instead of a sealed UiState, a failed load and a missing subject are blocking dialogs
      (Retry / Back) from `observeScreenContent`; `isLoading` defaults to `true` in the template.
      Per-section `status` later. ADR-017 Amendment 1.
- [x] `Outcome<T>` + `AppError` (ADR-009 Amendment 1): `outcomeOf { }`, `addExpense` returns `Outcome`,
      errors shown through overlays.
- [x] Load-failure follow-ups (PR #28 review):
  - [x] Root screen: a failed first load is an inline error with Retry (`ContentErrorMessage`), so system Back
    still leaves the app (ADR-017 Amendment 2). Errors after the first value moved to M2.
  - [x] `AppError` equality is by `code` only; `cause` stays for logs.
- [x] Review L4: `ScreenViewModelStore` keyed by class + key (runtime parameters are the key).
- [x] Review L5: grapheme-safe initial in `InitialAvatar` (pure Kotlin `firstGrapheme`; SwiftUI's `prefix(1)` already is).
- [x] Ops: rotate the build-number PAT, note the expiry date in `docs/ci.md`.
- [x] Release secrets in `.gitignore` (keystore config, `*.p8`, service-account JSON).
- [x] Static analysis in CI: ktlint (`plaza.ktlint`, rules in `.editorconfig`) + Android Lint with a baseline.
      detekt follows when 2.0 is stable (only alphas support Kotlin 2.4 now).
- [x] Kotlin warnings are errors on JVM/Android compilations (iOS while SwiftUI is deferred); the Koin plugin's
      "no entry point" notice is logged at info level.
- [x] Architecture tests (Konsist, pulled from M5): layer rules and "only assemblers start Koin / see data" in
      `tests/architecture`.

## M1. Split complete (still in-memory)

- [x] Create group, add/remove members (soft removal; the removed member's shares are kept or split among the
      others, ADR-020).
- [x] Edit and delete expense (one expense form for add and edit, ADR-020).
- [x] Unequal splits: exact amounts, shares, percent, with deterministic remainder allocation in
      `kernel` (remainder to me, ADR-019).
- [x] Balances and debt simplification ("who pays whom", greedy: at most n − 1 transfers, ADR-020).
- [x] Settle up (simulated transfer), settlement history (a "who pays whom" row opens it, ADR-020).
- [x] Domain and ViewModel tests for every rule above.

## Sign-in (between M1 and M2)

- [x] Sign-in UI: email + password, then a one-time code; `feature/auth` as a platform feature with an in-memory
      fake backend and a demo account (ADR-021).

## M2. Persistence and offline-first

- [x] Local database: Room KMP (Room 3), chosen with Budget (ADR-026).
- [x] `core:database`: done with Budget (ADR-026). One `plaza.db` for every mini-app in `app:database`, Split on
      Room with client-made UUIDs, a schema test; migrations start with the first release (ADR-027).
- [x] Preferences (DataStore KMP): default currency (also the Exchange rates base, ADR-023), theme, language;
      done with M3 Settings as a typed DataStore with a Protocol Buffers file (ADR-025).
- [ ] Exchange rates: keep the last snapshot in the database, so the first open offline shows it (ADR-023).
- [ ] Process death / app restart keeps state on all three clients.
- [x] Keep the sign-in session on the device, so a restart doesn't sign out; the splash waits for it and opens the main
      screen or sign-in (ADR-028). Encrypted since it holds tokens (ADR-034).
- [ ] Errors after the first value: a flow that fails once content is shown gets a non-blocking
      `NoInternet` / `GeneralError` instead of the blocking load-failure dialog (PR #28 review).

## M3. Super-app shell and a second mini-app

- [x] Home with mini-app tiles and the `MiniApp` registry, one back stack (ADR-022); replaced by Banking (ADR-041).
- [x] Second mini-app: Exchange rates (Frankfurter, no key), with the first network client `core:network`
      (Ktor), rates as decimals in `kernel`, an in-memory cache (ADR-023).
- [ ] Deep links into mini-apps.
- [x] Settings feature (platform feature, not a mini-app): theme, language (English / Ukrainian at runtime),
      default currency, sign-out; opened from a gear on the main screen (ADR-025).
- [x] Lock-free in-memory repositories: one immutable state in a `MutableStateFlow`, compare-and-set (ADR-024).
- [x] After sign-in, open Home instead of Split (`PostSignInNavigation` in `app:graph`, ADR-022).
- [x] Third mini-app: Budget on Room (categories with monthly limits, month donut on Canvas), with my shares of
      Split's expenses moved in from either app (ADR-026).
- [x] Fourth mini-app: Banking (accounts on a ledger, cards, paged history with Paging 3, transfers with an
      idempotency key), card payments imported into Budget (ADR-029).
- [x] Banking payments to other people: IBAN / card, kept recipients, pending status from a simulated recipient's
      bank with refunds, a one-time code above a threshold, Split debts paid through Banking (ADR-030).
- [x] Search in an account's history: text without case or accents, a period and an amount range (ADR-029).
- [x] Fifth mini-app: Chat: direct and Split group chats with text, quotes, edits, deletion and reactions, an
      outbox with retry, statuses, unread counts, money through Banking, simulated people (ADR-031).

## M4. Build variants and distribution

- [ ] `dev` / `prod` flavors + `debug` / `release` build types on Android; matching iOS
      configurations and schemes; side-by-side install. **ADR** (extends ADR-015)
- [ ] Release signing (secrets in CI), R8, `prod` build counter in use.
- [ ] Firebase App Distribution from "Distribute after merge".
- [ ] Changelog / release notes (release-please or manual).

## M5. Quality showcase

- [ ] Screenshot tests: Compose (Roborazzi or Paparazzi) and SwiftUI (swift-snapshot-testing).
      **ADR**
- [ ] UI tests: Compose UI test on the main flow, XCUITest on SwiftUI.
- [ ] Coverage report (Kover). (Konsist architecture tests: done in M0.)
- [ ] Debug panel with component catalog (postponed earlier).
- [ ] README: screenshots / short video of the three clients side by side.

## M6. Backend and networking

- [~] `server/` Ktor modular monolith, PostgreSQL via Docker (ADR-032): `server/app` starts, migrates and answers
      `/health`.
- [~] Feature `contract` modules shared by client and server (ADR-004): `shared/contract` and
      `feature/auth/contract` (ADR-033), `feature/chat/contract` (ADR-035), `feature/banking/contract` (ADR-036),
      `feature/kyc/contract` (ADR-037); the other
      mini-apps' come with their sync.
- [x] `core:network` (Ktor client): done with M3 (ADR-023); Problem Details errors and `ServerClient` (ADR-034).
- [x] Accounts and sign-in (ADR-033):
  - [x] Server: registration, sign-in with a one-time code by email, JWT + refresh rotation, profile, account deletion.
  - [x] App: sign in through the server, encrypted tokens, refresh on 401, sign-out wipes local data (ADR-034).
  - [x] App: registration, delete account (ADR-034), on the account page since ADR-045.
  - [x] Intro with log in, sign up and a demo without a server; sign-up asks for the person and leads to the identity
        check (ADR-040).
  - [x] App lock: PIN, biometrics on Android, "Are you still here?" after 10 minutes (ADR-042).
  - [x] The phone's password manager in sign-in and sign-up (ADR-021 Amendment 1). Credential Manager and passkeys need a
        domain that vouches for the app: later.
  - [x] Password reset: a code by email, then a new password (ADR-043).
  - [~] Country of residence (ADR-044): in sign-up and the profile, sets the first currency and the phone format.
        The profile can be changed on the server; the account page comes next.
  - [ ] Change the password in Settings, while signed in.
- [~] Chat between accounts (ADR-035):
  - [x] Direct chats: people by email, WebSocket signals, sync by version, the outbox sends to the server.
  - [ ] Money cards in direct chats.
  - [ ] Split group chats, after Split sync.
  - [ ] Push notifications.
- [x] Banking on the server (ADR-036):
  - [x] Server: accounts with a welcome bonus, cards, transfers, payments between people and to a simulated bank, codes
        by email, sync by version.
  - [x] App: "Open account", history from the server and readable offline, no demo accounts.
- [~] Identity check (KYC) and bank products (ADR-037, ADR-038):
  - [x] Server: the application, its review, the first account; accounts have a kind.
  - [x] KYC mini-app: the form and its status; accounts are opened only after the check, one per currency.
  - [x] Photos of the document and a selfie (ADR-039), with CameraX on Android.
  - [x] More accounts in other currencies, closing an empty one (ADR-046).
  - [x] Navigation: Banking is the main screen, the mini-apps are icons on it (ADR-041).
  - [x] Tabs at the bottom: Home, Chat, Account, Settings; the account page (ADR-045).
  - [x] Account page: phone, country and date of birth, each changed in a sheet (ADR-045).
  - [ ] Look of the app, reworked.
  - [ ] Deposits.
  - [ ] Credit card, then loans.
- [ ] Split sync: offline queue, idempotent operations, conflict rules. **ADR**

## SwiftUI catch-up

Since 2026-12-18 features ship Android-first (iOS-Compose shares the UI and keeps building). The native
SwiftUI client catches up here, on the same shared core: picked up again on 2026-12-24, one PR per part.

- [ ] Animated splash after the launch screen (ADR-013 Amendment 1).
- [ ] Every feature shipped Android-first since 2026-12-18 (list them here as they land):
  - [ ] Create group, add member, remove member with the shares choice (M1).
  - [ ] Expense form: split modes (equally, exact, shares, percent) with per-person values (M1).
  - [ ] Expense form: edit and delete (`ViewModels.expenseForm(route:)` replaces `addExpense(groupId:)`) (M1).
  - [ ] Group details: member balances and "Who pays whom" (`MemberItem.balance`, `transfers`) (M1).
  - [ ] Settle up sheet (`ViewModels.settleUp(route:)`) and the Payments section (`settlements`) (M1).
  - [ ] Sign-in: `IntroView` with the demo (ADR-040), `SignInView`, `SignUpView`, `VerifyCodeView`, `ForgotPasswordView` and `NewPasswordView` (ADR-043), `DeleteAccountView` (`AuthDestination`), `PlazaPasswordField` / `PlazaCodeField`
        twins, `ViewModels` factories; then the SwiftUI assembler uses `plazaModule` instead of its Split-first
        `Navigator` (ADR-021).
- [ ] Exchange rates: rates list with converter and the base currency sheet (`RatesRoute`, `RatesViewModel`,
      `BasePickerViewModel`) (ADR-023).
- [ ] Banking as the main screen with the mini-app icons (`OverviewViewModel`, a SwiftUI twin of `MiniAppShortcut`); Split
      stops being the SwiftUI root (ADR-041); closing an account and `ClosedAccountsViewModel` (ADR-046).
- [ ] Settings screen (`SettingsRoute.Settings`, `SettingsViewModel`), the main screen's personal header, Ukrainian strings in
      `Localizable.xcstrings`, and the language switch for SwiftUI (`AppleLanguages`, ADR-025).
- [ ] Budget: month, expense and category forms, Split import (`BudgetRoute`, six ViewModels), the "Move my shares
      to Budget" button in group details, chart colors in SwiftUI (ADR-026).
- [ ] Banking: overview, card details, paged history, transfer sheet (`BankingRoute`, four ViewModels), Budget's
      "From a card" import (ADR-029).
- [ ] Banking payments: send money (form, review, code), payment details, statuses in history, "Pay from Plaza
      Banking" in settle-up (ADR-030).
- [ ] Banking search: `.searchable` in the history, period and amount filters (ADR-029).
- [ ] Chat: chat list, new chat, conversation with the message menu and money cards (`ChatRoute`, three
      ViewModels), "Group chat" in group details, the badge on its icon (ADR-031).
- [ ] Identity check: status and the six-step form (`KycRoute`, two ViewModels), Banking's empty state (ADR-037). The camera
      for both iOS apps (ADR-039).
- [ ] App lock: the gate, the PIN screens and its settings (`AppLockRoute`, four ViewModels), Face ID and Touch ID for both iOS
      apps (ADR-042).
- [ ] Review L2: Swift 6 language mode (`isolated deinit` in `KotlinScreenModel`).
- [ ] Root screen inline load error (ADR-017 Amendment 2): render `contentError` with Retry in Groups; until then a
      failed first load on SwiftUI shows the skeleton only.

## Later (from ADR-001, not ordered)

Security (screenshot protection, sessions), receipts OCR,
wallet/budget with charts and CSV import, widgets, server-driven home, feature flags, more
mini-apps, binary size and build time tracking.

## Parking lot

Ideas that are not planned yet. Move into a milestone when picked.
