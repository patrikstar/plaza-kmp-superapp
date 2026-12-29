# Adding a screen

Every screen ships on Android, iOS-Compose and iOS-SwiftUI in the same PR (ADR-011). The patterns are in
[ADR-017](../adr/ADR-017-screen-template-and-ui-patterns.md).

## 1. Generate

```sh
./gradlew newScreen -Pfeature=split -Pname=AddExpense -Pargs=groupId:String
```

- `-Pname`: PascalCase, no `Screen` suffix. `-Pargs` (optional): `name:Type` pairs, comma-separated;
  types `String`, `Int`, `Long`, `Boolean`.
- Creates only new files and stops if any exists:

| File | Client |
|---|---|
| `feature/<f>/presentation/…/<screen>/<Name>Contract.kt` — `UiState`, `Intent`, `Effect` | shared |
| `feature/<f>/presentation/…/<screen>/<Name>ViewModel.kt` | shared |
| `feature/<f>/presentation/src/commonTest/…/<Name>ViewModelTest.kt` | shared |
| `feature/<f>/ui/…/<screen>/<Name>Screen.kt` — Route, Screen, previews | Android + iOS-Compose |
| `iosApp/Plaza/PlazaSwiftUI/<Name>/<Name>View.swift` — View, Screen, previews | iOS-SwiftUI |

New Swift files need no Xcode project edits: `PlazaSwiftUI` is a synchronized folder (Xcode 27 project format).

## 2. Paste the registrations

The task prints them with the exact file paths:

1. Route in `<Feature>Route` (`data object` or `data class` with the args).
2. `viewModel<<Name>ViewModel>()` in `<feature>PresentationModule`.
3. `entry<…>` in `<feature>Entries()` — Android and iOS-Compose.
4. `<name>_title`, `<name>_loading`, `<name>_placeholder` in the feature's `strings.xml`.
5. Typed factory in `umbrella/shared/…/ViewModels.kt` — Swift never sees Koin.
6. `case` in `<Feature>Destination.swift` — iOS-SwiftUI (does not compile until added).

## 3. Build the screen

- **Shared:** state and intents in the contract; logic in the ViewModel. Load the screen's content with
  `observeScreenContent(onBack = { navigator.back() }) { … }` (replace the generated `flowOf(Unit)`): a failed load
  is a blocking dialog with Retry / Back, a missing subject is `showNotFound()` (ADR-017). Blocking work:
  `launchWithLoading { }`; operations that can fail return `Outcome` → `.onError(::showError)` (ADR-009).
  Navigate with the `Navigator`, never with an effect. Data of the server: override `refreshContent()` for pull to refresh, then
  `refresh = viewModel.pullToRefresh(…)` in the scaffold and `.plazaRefreshable(refresh)` on the SwiftUI list.
- **Android / iOS-Compose:** `PlazaScreenScaffold`, `LoadingPlaceholder` + `SkeletonCard`, `StateMessage`,
  `PlazaListRow`, `LabeledAmount`. Effects only through `ObserveEffects`. Strings in `composeResources`.
- **iOS-SwiftUI:** `.plazaScreen(title:)`, `List` + `.plazaListStyle()` / `.plazaRowBackground()`, `PlazaListRow`,
  `.plazaLoading(accessibilityLabel:)`, `ContentUnavailableView`. Effects: `for await effect in model.effects` in a
  `.task {}`. Strings: `Localizable.xcstrings` (Xcode adds new keys on build).
- Previews for content, loading and empty states on both UI toolkits (load errors are dialogs, previewed in the
  catalogs).
- New reusable UI goes to `core:designsystem` / `PlazaDesignSystem` and the catalogs (`app:catalog`, `CatalogView`).

## 4. Check

```sh
./gradlew :feature:<f>:presentation:testAndroidHostTest assembleDebug
scripts/ci/build-ios-app.sh PlazaCompose Debug
scripts/ci/build-ios-app.sh PlazaSwiftUI Debug
```
