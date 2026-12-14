# feature/*

Each feature: `domain` (models, repository interfaces), `data` (implementations, internal), `presentation`
(ViewModels, contracts, public sealed `XxxRoute`), `ui` (Compose screens, `xxxEntries()`); later `contract`, `api`.
- Start screens with `./gradlew newScreen`; paste the printed registrations.
- ViewModels: `internal constructor`, created only by Koin (`viewModel<T>()`, `@InjectedParam` for route args).
- Validation and money rules live in shared Kotlin, never in a UI. Errors are enums/codes; UIs localize.
- Strings: Compose in `ui/src/commonMain/composeResources`; SwiftUI copy lives in `iosApp`.
- Tests: ViewModel tests with Turbine and a real `Navigator`; repository tests in `data`.
- Feature parity: a change here usually needs the SwiftUI side in `iosApp/Plaza/PlazaSwiftUI/<Feature>`.
