# umbrella/*

iOS frameworks, static (ADR-006, ADR-012).
- `shared/` → `Shared` for SwiftUI, with SKIE. `export()` only presentation and navigation modules, and an `api` with routes.
  Swift gets typed factories in `ViewModels` (`ViewModels.shared.groups(store:)`) and `ScreenViewModelStore`;
  never Koin, generics or `KClass`.
- `sharedCompose/` → `SharedCompose`, no SKIE; Swift calls only `MainViewController()`.
- Both declare `initKoin()` (Swift: `KoinInitKt.doInitKoin()`): own module (`AppInfo`, `ServerAddress`, `DataStoreDirectory`,
  `DatabaseDirectory`) + `plazaModule` (`app/graph`).
- `Shell`, `UserActivity` and `Kernel` in `shared/` are what the SwiftUI shell and fields need besides ViewModels.
- Two exported types of one name get a `_` in Swift, and a function `new…` becomes `doNew…`: give them other names in Kotlin.
- No SKIE-only API tricks: sealed types, Flow, suspend only.
