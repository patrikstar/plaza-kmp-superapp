# app/*

- `shell/`: `PlazaApp` = theme + Navigation 3 `NavDisplay` over `Navigator.backStack` + `ModalSheetSceneStrategy`.
  Theme and language come from `AppSettingsSource` (`settings:api`); `ProvideAppLanguage` is expect/actual (ADR-025).
  `AnimatedSplash` plays before the first screen (ADR-013 Amendment 1): its first frame must equal the system splash.
  `PlazaApp(gate = …)` wraps the screens: the assemblers pass `AppLockGate` (ADR-042).
  Tabs (ADR-045): every `AppTab` in Koin, drawn with the `TabAppearance`s the assemblers pass as `PlazaApp(tabs = …)`; the bar is part of
  each tab's entry (`AppTabs`).
  Knows no feature; features pass their `entry<…>` providers. The icons on the main screen come from `bankingEntries(miniApps)`:
  each mini-app's `ui` exposes a `MiniAppAppearance`, the assemblers (`MainActivity`, `MainViewController`) list them.
- `graph/`: `plazaModule`, the Koin graph shared by all three assemblers (start route `AuthRoute.Intro` + every
  core/feature module). A new feature module is added
  here once (ADR-007 Amendment 2). It also binds `PostSignInNavigation`: sign-in leads to Banking, a new account on to the identity check (ADR-040, ADR-041), `OpenAppSettings`, `CurrentProfile` and `AppLockState`
  (ADR-025), `MoveExpensesToBudget` (Split → Budget, ADR-026), `OpenTransfers` (Accounts → Transfers, ADR-047), `AppStart`: the stored session picks Banking or
  the intro before the first frame (ADR-028), `SessionWatch`: the end of a session opens the intro, and `LocalUserData`:
  sign-out empties the database (ADR-034) and the pictures (`ServerImages`, ADR-050), `OpenAppLock`, `OpenProfile` and `IdentityState` (ADR-045), and `ProtectedSession` + `AppLock`, which `AppStart` starts first (ADR-042). So no repository may remember what is in the database.
- `database/`: the app's one Room database (ADR-027): `PlazaDatabase` lists every feature's entities, Room's
  processor generates their DAOs here, `plazaDatabaseModule` binds the database, `DatabaseTransactions` and each
  DAO. Schema in `schemas/`, checked by `PlazaDatabaseSchemaTest`; a change is a new version with
  a migration in `Migrations.kt` (ADR-047). A feature with tables adds them here once.
- `databaseTesting/`: `inMemoryDatabase()` for the data layers' tests; only `commonTest.dependencies` may use it.
- `demo/`: the demo (ADR-040): `InAppDemoServer` answers for our server from memory, `LocalDemoData` fills Split and
  Budget. A new endpoint that a screen needs also needs an answer here. The photos of its listings are files in `demoPhotos/`
  (Compose resources, so not in the SwiftUI app); every one needs a free license and a line in `PHOTOS.md`.
- `android/`: assembler. Starts Koin with `plazaModule` plus its own `AppInfo`, `DemoPhotos`, `ServerAddress`, `DataStoreDirectory` and `DatabaseDirectory` definitions (needed for the
  Koin compile-time graph check, ADR-007). Build number comes from `-Pplaza.buildNumber` (ADR-015), never hard-coded.
- `catalog/`: design-system showcase; add every new shared component here.
