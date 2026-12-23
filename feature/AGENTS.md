# feature/*

Features: `auth`, `settings`, `applock` (platform), `split`, `rates`, `budget`, `banking`, `chat`, `kyc` (mini-apps; `banking` is the main screen, ADR-041; `chat` is a tab, ADR-045). Each feature: `domain` (models, repository interfaces), `data` (implementations, internal), `presentation`
(ViewModels, contracts, public sealed `XxxRoute`), `ui` (Compose screens, `xxxEntries()`); `api` when other features
read it (`settings:api`: `AppSettings`, `AppSettingsSource`, ADR-025; `split:api`: `SplitExpensesSource`, `SplitPeopleSource` (ADR-030),
`rates:api`: `ExchangeRateSource`, ADR-026; `banking:api`: `CardPaymentsSource`, ADR-029, `CompletedPaymentHandler`, ADR-030, `ReferencedPaymentsSource`, ADR-031;
`kyc:api`: `IdentityStatusSource`, ADR-037; `auth:api`: `SignedInUserSource`, ADR-041); `database` for a Room schema (ADR-026, seen only by its `data`);
`contract` for the API shared with the server (ADR-032; `auth`, `banking`, `chat`, `kyc`), seen only by its `data`.
- Another feature is reached only through its `api`, or through a `fun interface` the app graph implements
  (`PostSignInNavigation`, `OpenProfile`, `OpenAppSettings`, `CurrentAccount`, `AppLockState`, `IdentityState`, `MoveExpensesToBudget`, `PayThroughBanking`,
  `PayFromChat`, `OpenIdentityCheck`, `OpenBank`, `OpenAppLock`).
- A mini-app (ADR-022): `object XxxMiniApp : MiniApp` next to its routes, bound in its presentation module
  (`single { XxxMiniApp } bind MiniApp::class`), plus `xxxMiniAppAppearance` (with its own `PlazaTint`) in `ui` that the assemblers pass to
  `bankingEntries()`; the main screen shows it as an icon (ADR-041). Platform features (`auth`, `settings`, `applock`), Banking and Chat have none.
- A tab (ADR-045; Banking, Chat, Auth's account page, Settings): `XxxTab : AppTab` bound in Koin, plus `xxxTabAppearance` in `ui` that the
  assemblers pass to `PlazaApp()`. Its screen has `PlazaAppBar.Centered`, no back arrow, and loads with `onBack = null`.
- Start screens with `./gradlew newScreen`; paste the printed registrations.
- ViewModels: `internal constructor`, created only by Koin (`viewModel<T>()`, `@InjectedParam` for route args).
- Validation and money rules live in shared Kotlin, never in a UI. Errors are enums/codes; UIs localize.
- Strings: Compose in `ui/src/commonMain/composeResources`, every one in `values` (English) and `values-uk`
  (ADR-025); SwiftUI copy lives in `iosApp`.
- Tests: ViewModel tests with Turbine and a real `Navigator`; repository tests in `data` (Room ones on an in-memory
  database with the bundled driver, `androidHostTest` and `iosTest`).
- Feature parity: Android-first since 2026-12-18; the SwiftUI side in `iosApp/Plaza/PlazaSwiftUI/<Feature>` comes
  with the SwiftUI catch-up.
