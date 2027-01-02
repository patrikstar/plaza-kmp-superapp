# feature/*

Features: `auth`, `profile`, `settings`, `applock` (platform), `accounts` (with cards), `transfers`, `split`, `rates`, `budget`, `banking`, `chat`, `kyc`, `loans`, `marketplace`, `subscriptions`, `tickets` (mini-apps; `banking` is only the main screen over `accounts` and `transfers`, ADR-041, ADR-047; `chat` is a tab, ADR-045). Each feature: `domain` (models, repository interfaces), `data` (implementations, internal), `presentation`
(ViewModels, contracts, public sealed `XxxRoute`), `ui` (Compose screens, `xxxEntries()`); `api` when other features
read it (`settings:api`: `AppSettings`, `AppSettingsSource`, ADR-025; `split:api`: `SplitExpensesSource`, `SplitPeopleSource` (ADR-030), `SplitBankPaymentsSource`, `OpenSplit` (ADR-054),
`rates:api`: `ExchangeRateSource`, ADR-026; `accounts:api`: `AccountsSource`, `CardPaymentsSource`, `AccountsRoute`; `transfers:api`: `TransferCards`, `CompletedPaymentHandler`, `TransfersRoute`, ADR-047;
`chat:api`: `DirectChats`, `ChatRoute`, ADR-050; `kyc:api`: `IdentityStatusSource`, ADR-037; `auth:api`: `UserSession` (ADR-048), `SignedInUserSource`, `ResidenceSource`, ADR-041); `database` for a Room schema (ADR-026, seen only by its `data`);
`contract` for the API shared with the server (ADR-032; `accounts`, `auth`, `chat`, `kyc`, `loans`, `marketplace`, `profile`, `split`, `subscriptions`, `tickets`, `transfers`), seen only by its `data`.
- Another feature is reached only through its `api`, or through a `fun interface` the app graph implements
  (`PostSignInNavigation`, `OpenProfile`, `OpenAppSettings`, `CurrentProfile`, `AppLockState`, `IdentityState`, `MoveExpensesToBudget`, `PayThroughBanking`,
  `OpenTransfers`, `OpenIdentityCheck`, `OpenBank`, `OpenAppLock`). One exception: Banking shows cards and ledger lines with the
  `presentation` and `ui` of Accounts (ADR-047).
- An account is a bank account; the user has a `profile` (ADR-048). `profile` → `auth:api`, never the other way.
- Dependencies go one way: `banking` → `transfers` → `accounts`. Accounts knows neither of the other two. To move money, open a
  `TransfersRoute`; never build a second form for it.
- A mini-app (ADR-022): `object XxxMiniApp : MiniApp` next to its routes, bound in its presentation module
  (`single { XxxMiniApp } bind MiniApp::class`), plus `xxxMiniAppAppearance` (with its own `PlazaTint`) in `ui` that the assemblers pass to
  `bankingEntries()`; the main screen shows it as an icon (ADR-041). A number on that icon is a `MiniAppBadge` bound the same way.
  Platform features (`auth`, `profile`, `settings`, `applock`), Banking and Chat have none.
- Marketplace (ADR-050): only the unfiltered feed, my listings and my orders are kept in Room; a search needs the network. Buying opens
  `MarketplaceRoute.Checkout` (meet, or a parcel locker, ADR-051), then `TransfersRoute.PayHeld`; the payment's id is the order's. Pictures of our
  server go through `PlazaPhoto`, which loads them with the signed-in client (`core:images`).
- Subscriptions (ADR-052): the date of a payment is counted by `BillingSchedule` in `contract`, on the server and here. A service's icon
  is found by its id (`ServiceIcons.kt`), and every one has a line in `ui/ICONS.md`; without an icon it is a letter on the brand's color.
  The server charges the card; the app only sends `cardId` and shows the last `Charge`. Cards come from `accounts:api` (`ObservePayingCards`).
- Tickets (ADR-056): only bought orders are in Room; the hold, the offers and the plans are in memory. `observeTakenSeats` follows the
  server while it is collected. A plan is drawn from the server's coordinates (`SeatPlanCanvas`), and `SeatsViewModel` tells my own held
  seats from somebody else's. Times are those of the clock at the station (`WallTimeUi`). A hall is wider than a phone: `PlanZoom` shows
  all of it first, and a seat is chosen only when it is big enough. Posters are drawn (`FilmPoster`). The demo's trains and films are in `app/demo`.
- Savings (ADR-055) are accounts of the kind `Savings`: `observeAccounts()` has only current ones, `observeSavings()` the others with
  their rate. Only a transfer between own accounts offers both.
- Loans (ADR-055): `LoanSchedule` in `contract` counts the payments and the cost, on the server and here (`CalculateLoanCost`). The main
  screen reads them through `loans:api` and opens `LoansRoute`; Loans has no icon of its own. The bank decides and takes the payments;
  the app sends requests and shows `LoansRepository.observeLoans()`, which is readable offline.
- To write to a person known by id: `DirectChats.open`, then `ChatRoute.Conversation` with a text to start from. It tells nobody's
  email, so `Contact.email` may be `null`.
- A tab (ADR-045; Banking, Chat, the user's profile, Settings): `XxxTab : AppTab` bound in Koin, plus `xxxTabAppearance` in `ui` that the
  assemblers pass to `PlazaApp()`. Its screen has `PlazaAppBar.Centered`, no back arrow, and loads with `onBack = null`.
- A screen that shows data of the server has pull to refresh (ADR-017 Amendment 6): `refreshContent()` in the ViewModel asks the
  repository's `refresh()`, for its own data only. Forms and local data have none.
- Start screens with `./gradlew newScreen`; paste the printed registrations.
- ViewModels: `internal constructor`, created only by Koin (`viewModel<T>()`, `@InjectedParam` for route args).
- Validation and money rules live in shared Kotlin, never in a UI. Errors are enums/codes; UIs localize.
- Strings: Compose in `ui/src/commonMain/composeResources`, every one in `values` (English) and `values-uk`
  (ADR-025); SwiftUI copy lives in `iosApp`.
- Tests: ViewModel tests with Turbine and a real `Navigator`; repository tests in `data` (Room ones on an in-memory
  database with the bundled driver, `androidHostTest` and `iosTest`).
- Feature parity: Android-first since 2026-12-18; the SwiftUI side in `iosApp/Plaza/PlazaSwiftUI/<Feature>` comes
  with the SwiftUI catch-up.
