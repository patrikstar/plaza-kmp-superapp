# app/*

- `shell/`: `PlazaApp` = theme + Navigation 3 `NavDisplay` over `Navigator.backStack` + `ModalSheetSceneStrategy`.
  Knows no feature; features pass their `entry<…>` providers.
- `android/`: assembler. Lists Koin modules explicitly and declares its own `AppInfo` definition (needed for the
  Koin compile-time graph check, ADR-007). Build number comes from `-Pplaza.buildNumber` (ADR-015), never hard-coded.
- `catalog/`: design-system showcase; add every new shared component here.
