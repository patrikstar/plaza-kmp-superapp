# umbrella/*

iOS frameworks, static (ADR-006, ADR-012).
- `shared/` → `Shared` for SwiftUI, with SKIE. `export()` only presentation and navigation modules.
  Swift gets typed factories in `ViewModels` (`ViewModels.shared.groups(store:)`) and `ScreenViewModelStore`;
  never Koin, generics or `KClass`.
- `sharedCompose/` → `SharedCompose`, no SKIE; Swift calls only `MainViewController()`.
- Both declare `initKoin()` (Swift: `KoinInitKt.doInitKoin()`): own module (`AppInfo`, `ServerAddress`, `DataStoreDirectory`,
  `DatabaseDirectory`) + `plazaModule` (`app/graph`).
  Exception until SwiftUI has sign-in screens: `shared/` uses `plazaFeaturesModule` + its own Split-first
  `Navigator` (ADR-021).
- No SKIE-only API tricks: sealed types, Flow, suspend only.
