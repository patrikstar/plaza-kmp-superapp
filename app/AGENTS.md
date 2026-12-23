# app/*

- `shell/`: `PlazaApp` = theme + Navigation 3 `NavDisplay` over `Navigator.backStack` + `ModalSheetSceneStrategy`.
  Theme and language come from `AppSettingsSource` (`settings:api`); `ProvideAppLanguage` is expect/actual (ADR-025).
  `AnimatedSplash` plays before the first screen (ADR-013 Amendment 1): its first frame must equal the system splash.
  Knows no feature; features pass their `entry<…>` providers. Home's tiles come from `homeEntries(appearances)`:
  each mini-app's `ui` exposes a `MiniAppAppearance`, the assemblers (`MainActivity`, `MainViewController`) list them.
- `graph/`: `plazaModule`, the Koin graph shared by all three assemblers (start route `AuthRoute.SignIn` + every
  core/feature module; `plazaFeaturesModule` is the same without the `Navigator`). A new feature module is added
  here once (ADR-007 Amendment 2). It also binds `PostSignInNavigation`: sign-in leads to Home (ADR-021, ADR-022), `OpenSettings`, `OpenDeleteAccount` and `SignOut`
  (ADR-025), `MoveExpensesToBudget` (Split → Budget, ADR-026), `AppStart`: the stored session picks Home or
  sign-in before the first frame (ADR-028), `SessionWatch`: the end of a session opens sign-in, and `LocalUserData`:
  sign-out empties the database (ADR-034). So no repository may remember what is in the database.
- `database/`: the app's one Room database (ADR-027): `PlazaDatabase` lists every feature's entities, Room's
  processor generates their DAOs here, `plazaDatabaseModule` binds the database, `DatabaseTransactions` and each
  DAO. Schema in `schemas/`, checked by `PlazaDatabaseSchemaTest`. A feature with tables adds them here once.
- `android/`: assembler. Starts Koin with `plazaModule` plus its own `AppInfo`, `ServerAddress`, `DataStoreDirectory` and `DatabaseDirectory` definitions (needed for the
  Koin compile-time graph check, ADR-007). Build number comes from `-Pplaza.buildNumber` (ADR-015), never hard-coded.
- `catalog/`: design-system showcase; add every new shared component here.
