# feature/*

Features: `auth`, `home` (platform), `split`, `rates` (mini-apps). Each feature: `domain` (models, repository interfaces), `data` (implementations, internal), `presentation`
(ViewModels, contracts, public sealed `XxxRoute`), `ui` (Compose screens, `xxxEntries()`); later `contract`, `api`.
- A mini-app (ADR-022): `object XxxMiniApp : MiniApp` next to its routes, bound in its presentation module
  (`single { XxxMiniApp } bind MiniApp::class`), plus `xxxMiniAppAppearance` in `ui` that the assemblers pass to
  `homeEntries()`. A platform feature (`auth`, `home`) has neither.
- Start screens with `./gradlew newScreen`; paste the printed registrations.
- ViewModels: `internal constructor`, created only by Koin (`viewModel<T>()`, `@InjectedParam` for route args).
- Validation and money rules live in shared Kotlin, never in a UI. Errors are enums/codes; UIs localize.
- Strings: Compose in `ui/src/commonMain/composeResources`; SwiftUI copy lives in `iosApp`.
- Tests: ViewModel tests with Turbine and a real `Navigator`; repository tests in `data`.
- Feature parity: a change here usually needs the SwiftUI side in `iosApp/Plaza/PlazaSwiftUI/<Feature>`.
