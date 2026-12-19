# app/*

- `shell/`: `PlazaApp` = theme + Navigation 3 `NavDisplay` over `Navigator.backStack` + `ModalSheetSceneStrategy`.
  Knows no feature; features pass their `entry<…>` providers.
- `graph/`: `plazaModule`, the Koin graph shared by all three assemblers (start route `AuthRoute.SignIn` + every
  core/feature module; `plazaFeaturesModule` is the same without the `Navigator`). A new feature module is added
  here once (ADR-007 Amendment 2). It also binds `PostSignInNavigation`: where sign-in leads (ADR-021).
- `android/`: assembler. Starts Koin with `plazaModule` plus its own `AppInfo` definition (needed for the
  Koin compile-time graph check, ADR-007). Build number comes from `-Pplaza.buildNumber` (ADR-015), never hard-coded.
- `catalog/`: design-system showcase; add every new shared component here.
