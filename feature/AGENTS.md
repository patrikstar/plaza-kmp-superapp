# feature/*

Features: `auth`, `home`, `settings` (platform), `split`, `rates` (mini-apps). Each feature: `domain` (models, repository interfaces), `data` (implementations, internal), `presentation`
(ViewModels, contracts, public sealed `XxxRoute`), `ui` (Compose screens, `xxxEntries()`); `api` when other features
read it (`settings:api`: `AppSettings`, `AppSettingsSource`, ADR-025); later `contract`.
- Another feature is reached only through its `api`, or through a `fun interface` the app graph implements
  (`PostSignInNavigation`, `OpenSettings`, `SignOut`).
- A mini-app (ADR-022): `object XxxMiniApp : MiniApp` next to its routes, bound in its presentation module
  (`single { XxxMiniApp } bind MiniApp::class`), plus `xxxMiniAppAppearance` in `ui` that the assemblers pass to
  `homeEntries()`. A platform feature (`auth`, `home`, `settings`) has neither.
- Start screens with `./gradlew newScreen`; paste the printed registrations.
- ViewModels: `internal constructor`, created only by Koin (`viewModel<T>()`, `@InjectedParam` for route args).
- Validation and money rules live in shared Kotlin, never in a UI. Errors are enums/codes; UIs localize.
- Strings: Compose in `ui/src/commonMain/composeResources`, every one in `values` (English) and `values-uk`
  (ADR-025); SwiftUI copy lives in `iosApp`.
- Tests: ViewModel tests with Turbine and a real `Navigator`; repository tests in `data`.
- Feature parity: Android-first since 2026-12-18; the SwiftUI side in `iosApp/Plaza/PlazaSwiftUI/<Feature>` comes
  with the SwiftUI catch-up.
