# ADR-017: Screen template and shared UI patterns

- **Status:** Accepted (amended: load failure and not found as blocking dialogs, see "Amendment 1"; root screens
  show a failed load inline, see "Amendment 2"; compact app bar and action bar, see "Amendment 4"; kinds of app bar, see "Amendment 5";
  pull to refresh, see "Amendment 6")
- **Date:** 2026-12-13
- **Refines:** [ADR-005](ADR-005-presentation-contract.md), [ADR-010](ADR-010-design-system.md)

## Context
Split has two screens on three clients. Building them showed what every next screen repeats: the scaffold with a
collapsing large title and back arrow, skeleton loading, empty / not-found messages, list rows with labeled amounts,
the "wrap a Kotlin ViewModel in Swift" model, and (soon) blocking loading plus error dialogs. Copying that per screen
means drift between screens and between the three clients. A screen should start from a template, built from shared
pieces, so the work per screen is its own content.

## Decision
### 1. Shared components live in `core:designsystem` (option A)
Compose components in `core/designsystem` (package `component`), SwiftUI twins in the `PlazaDesignSystem` package:

| Compose | SwiftUI |
|---|---|
| `PlazaScreenScaffold(title, onBack?)` | `.plazaScreen(title:)` (NavigationStack provides back) |
| `LoadingPlaceholder`, `SkeletonCard`, `SkeletonBar` | `.plazaLoading(accessibilityLabel:)` (redacted real rows) |
| `StateMessage(title, body, icon)` for a whole screen, `SectionMessage(title, body)` for one section | system `ContentUnavailableView` |
| `SectionHeader`, `LazyListScope.sectionHeader` | `Section("…")` |
| `PlazaListRow(title, subtitle, onClick?, trailing)` | `PlazaListRow(title:subtitle:showsDisclosure:trailing:)` + `.plazaListStyle()`, `.plazaRowBackground()` |
| `LabeledAmount`, `amountAccessibilityLabel`, `String.withoutSign()` | same names |
| `InitialAvatar` | `InitialAvatar` |
| — | `ToastView` |

The back arrow and design-system copy ("Back", overlay texts) are `core:designsystem` Compose resources, merged at
build time with the generated fonts (Compose resources take one directory per source set).

Alternatives: a separate `core:ui` module now (rejected: one more module with two consumers; revisit when
`core:designsystem` needs things a pure design system shouldn't know, which has started — see 2), or keeping
components per feature (rejected: drift).

### 2. Screen overlays: one layer for blocking loading and dialogs
`MviViewModel` exposes `overlays: StateFlow<ScreenOverlays>` next to `state`:
- `ScreenOverlays(loadingCount, dialogs)`; `isLoading` is `loadingCount > 0`, so two parallel jobs don't hide each
  other's indicator. `dialog` is the last open one.
- `ScreenDialog` is sealed: `GeneralError`, `NoInternet`, and `FeatureDialog` — an open interface features implement
  (`data class ConfirmDelete(…) : ScreenDialog.FeatureDialog`). Dialogs carry data, never text. Plain sealed types,
  no Parcelable / `java.lang.Class`: commonMain only, and SKIE gives Swift `onEnum(of:)`.
- Protected API: `launchWithLoading { }`, `showDialog`, `showError(throwable)`, `dismiss<T>()` (by `KClass`). The
  UI calls `onDialogDismissed(dialog)`. (Amendment 3 trimmed what no screen used.)
- `launchWithLoading` hides the indicator in `finally` (never sticks), rethrows `CancellationException`, and maps
  failures to dialogs by ADR-009 code: `client.network.no_connection` → `NoInternet`, anything else →
  `GeneralError`. Codes come from `CodedError` / `ClientErrorCodes` in `core:common`.
- Skeleton loading of a screen's own content stays in its `UiState` (`isLoading`): the overlay layer is for work that
  blocks the whole screen (submit, delete).
- Rendering: Compose `ScreenOverlays(overlays, onDismiss, featureDialog)` in `core:designsystem` (package `overlay`;
  loading = non-dismissable dialog, errors = `AlertDialog`), SwiftUI `.plazaOverlays(_:onDismiss:)` in the app
  (`PlazaSwiftUI/Common`, it needs the Kotlin types), mapped to `.alert` and a modal loading overlay.
- This makes `core:designsystem` depend on `core:presentation` (for `ScreenOverlays`). Accepted for now; it is the
  first candidate to move when `core:ui` is split out.

### 3. Effects
- `emit` uses `trySend` on a `Channel.UNLIMITED`: ordered, never drops, never suspends, no coroutine per effect
  (previously `launch { send() }` — order was not guaranteed and a coroutine was created per effect).
- Compose collects effects only through `ObserveEffects` (moved to `core:designsystem`, package `effect`):
  `repeatOnLifecycle(STARTED)` + `Dispatchers.Main.immediate`. SwiftUI collects `model.effects` in `.task {}`.

### 4. One generic Swift model
`KotlinScreenModel<State, Intent, Effect>` (`PlazaSwiftUI/Common`) replaces the per-screen `GroupsModel` /
`GroupDetailsModel`: it owns the `ScreenViewModelStore` (cleared in `deinit`), mirrors `state` and `overlays`, exposes
`effects`, `send(_:)`, `dismiss(_:)`. Verified with Kotlin 2.4.20 + SKIE 0.10.15: Swift sees the base class as
`MviViewModel<State, Intent, Effect>` and SKIE converts its `StateFlow`s with the generic type intact. Screens declare
`typealias GroupsModel = KotlinScreenModel<GroupsUiState, any GroupsIntent, any GroupsEffect>` and create it with a
typed factory: `GroupsModel { ViewModels.shared.groups(store: $0) }`.

### 5. SavedStateHandle only for forms
Screens whose state comes from a repository don't need it (the repository survives, ADR-016 routes are not persisted).
Form screens (unsaved user input) will use it. `lifecycle-viewmodel-savedstate` is multiplatform at 2.11.0 (checked
on Maven Central 2026-12-13, iOS artifacts published), but no helper is added yet: there is no form screen to shape
it, and the SwiftUI `ScreenViewModelStore` has no `SavedStateRegistryOwner`, so a `SavedStateHandle` would need its
own design on iOS. Decide with the first form (Add expense).

### 6. Use case interfaces
`core:common` defines `fun interface SuspendUseCase<in P, out R>` (a `FlowUseCase` was dropped by Amendment 3).
Only for logic (ADR-003): no pass-through use cases, existing repository reads stay as they are. Errors are part of `R` (the `Outcome` type of ADR-009 once the data layer can fail), no callbacks.

### 7. Screen generator creates files only (option B)
`./gradlew newScreen -Pfeature=split -Pname=AddExpense [-Pargs=groupId:String]` (`plaza.screen.generator` on the root
project; logic and templates in `build-logic/screen-generator`, unit-tested) creates the contract, ViewModel,
ViewModel test, Compose Route + Screen + previews and SwiftUI View + Screen + previews, then prints the lines to paste
into existing files (route, Koin module, `splitEntries()`, strings, umbrella `ViewModels`, `SplitDestination`).
It fails if any target file exists and never edits existing files. Guide: `docs/guides/new-screen.md`.

Alternatives: (A) copy an existing screen by hand — drift; (C) generator that also patches registrations —
rejected for now: patching Kotlin/Swift sources reliably needs parsing, and a wrong patch in a shared file is worse
than six printed lines. The SwiftUI `switch` and Koin compile-time checks catch a forgotten paste anyway.

## Amendment 1 (2026-12-14): a failed load and a missing subject are blocking dialogs
Screens had `isLoading` / `isNotFound` flags and a "not found" message instead of content; a failed load left the
screen empty behind a general error. A sealed `Loading / Content / NotFound / Failed` UiState was considered and
rejected for whole-screen loads: without content the screen has nothing to show, so the user has to decide —
retry or leave.
- **`observeScreenContent(onBack, onValue)`** in `MviViewModel` loads a screen's content from a `Flow` (one per
  screen). If the flow fails, `ScreenDialog.LoadFailed(code, canGoBack)` opens over the skeleton; the state is not
  touched. A missing subject (the flow emits `null`) is `showNotFound()` → `ScreenDialog.NotFound`.
- **Both are blocking:** no tap outside, no system back; only their buttons. `LoadFailed`: Retry and Back
  (no-connection or general copy by `code`); `NotFound`: Back. The UI reports a button with the public
  `onDialogAction(dialog, ScreenDialogAction.Retry | Back)` (Compose `ScreenOverlays(onAction = …)`, SwiftUI
  `.plazaOverlays(onAction:)` via `KotlinScreenModel.onDialogAction`). Retry closes the dialog and collects the flow
  again (the previous collection is cancelled); Back closes it and runs `onBack`. `LoadFailed.attempt` counts
  failures in a row, so a retry that fails at once still changes the overlays: SwiftUI hides an alert on tap and
  would otherwise not show the same dialog again.
- **Back stays out of the base class.** `onBack` is a parameter of `observeScreenContent`, usually
  `{ navigator.back() }`: `MviViewModel` doesn't depend on navigation, and a screen can't forget to wire Back (an
  overridable hook could silently do nothing). A root screen passes `null` (`canGoBack = false`): Retry only.
- **UiState keeps `isLoading` (default `true`) + content.** `isNotFound` is removed from Group details and Add
  expense; the "not found" `StateMessage` / `ContentUnavailableView` branches are gone. `StateMessage` stays for
  empty states.
- **Partial failures later:** when a screen loads independent sections and one of them fails, that section gets its
  own `status: Loading | Ready | NotFound | Failed` in `UiState`, with an inline retry. Not needed by any screen yet.
- **Generator:** new screens start with `isLoading = true` and load through `observeScreenContent` (a `flowOf(Unit)`
  placeholder with a TODO).

## Amendment 2 (2026-12-18): a root screen shows a failed load inline
On Android the blocking `LoadFailed` dialog consumes system Back. On a root screen (`onBack = null`) there is no
Back button in the dialog either, so while the first load fails the app can't be left with Back (only Home).
- **`ScreenOverlays.contentError: ContentError(code, attempt)`** replaces the dialog when `observeScreenContent` has
  no `onBack`. It is cleared by the next value. Screens with `onBack` keep the blocking dialog (Amendment 1).
- **UI:** the screen renders `ContentErrorMessage(error, onRetry, contentPadding)` (`core:designsystem`, a
  `StateMessage` with a Retry button, no-connection or general copy by `code`) first in its content `when`, before
  the skeleton. Retry calls the public `onContentRetry()`: the error is cleared (the skeleton shows again) and the
  flow is collected again; a new failure gets the next `attempt`.
- **Why in overlays, not in `UiState`:** every root screen gets it without new state fields, like the dialogs; a
  per-section `status` (below) is still the plan for screens with independent sections.
- `LoadFailed.canGoBack` is now always true; it stays until the SwiftUI client catches up (Android-first since
  2026-12-18), where the inline error isn't rendered yet.

## Amendment 3 (2026-12-21): only the API screens use
- `MviViewModel` loses `showGeneralError`, `showNoInternet` and `dismissAll` (no screen called them; `showDialog` and
  `showError` cover them); `showLoading`/`hideLoading` and `collectInViewModelScope` become private
  (`launchWithLoading` and `observeScreenContent` are the ways in).
- `core:common` loses `FlowUseCase` and the `useCase()` shortcuts: no use case streams or takes `Unit`. Add them back
  with the first one that does.
- Copy every screen shows the same way lives in `core:designsystem` as `PlazaStrings`: amount input errors, a month
  inside a date, Retry. `PlazaSheetHeader` says "Cancel" unless told otherwise.

## Amendment 4 (2026-12-23): compact app bar and action bar
Part of the warm look ([ADR-010](ADR-010-design-system.md) Amendment 1).
- `PlazaScreenScaffold` has one compact app bar; the collapsing large title is gone. SwiftUI keeps its large titles.
- `actionBar` replaces `floatingActionButton`: the main actions stay below the list and the content padding includes them.
- New components: `TintTile`, `PlazaFilterChip`, `PlazaRowGroup` + `PlazaGroupedRow`; `PlazaListRow` has a `leading` slot.
  No SwiftUI twins yet.

## Amendment 5 (2026-12-23): kinds of app bar
The compact bar was clumsy: a section's name in the most visible place, as large as the totals below it, a gap under it, content
cut off by a straight line, thin icons standing in nothing.

Options considered:
1. **Personal header on the main screen, round buttons and a small centered title inside** — chosen for Banking.
2. No bar: a large title in the list and floating buttons. More room while scrolling, but inner screens start lower.
3. **A bar in the mini-app's tint** — chosen for the other mini-apps, later. In Banking it would compete with the bank cards.

Decision:
- `PlazaScreenScaffold(appBar = …)` takes a `PlazaAppBar`: `Compact` (the default, unchanged), `Centered`, `Personal`. It is a
  sealed type so that the tinted bar can carry its `PlazaTint`.
- Banking uses `Personal` on its main screen and `Centered` on the others. A mini-app uses one kind on all its screens.
- Under `Centered` and `Personal` the content fades out in the gap below the bar. The fade needs no scroll state: over
  unscrolled content it covers only the canvas.
- **Next:** `PlazaAppBar.Tinted(tint)` for Split, Exchange rates, Budget, Chat and Identity check, with the tint of their icon
  (ADR-010 Amendment 1). Until then they keep `Compact`.
- Android; iOS-Compose gets it through shared code, not built while iOS is paused. No SwiftUI twin.

## Amendment 6 (2026-12-29): pull to refresh
Screens follow the server by themselves (a live connection, reconnecting after a pause). After a bad connection the user still
wants to ask right away, and to learn whether what they see is current.

Options considered:
1. **One mechanism in `MviViewModel` and the scaffold; a screen only says what to ask for** (chosen).
2. `isRefreshing` and an error in every `UiState`, as Exchange rates had it: the same code in 15 ViewModels, and each one could
   tell of a failure differently.

Decision:
- **ViewModel:** a screen overrides `refreshContent(): Outcome<Unit>` and asks the server for its own data only. What is new comes
  through the flow it already observes. The public `onRefresh()` runs it, ignores another pull meanwhile, and shows the
  indicator for at least half a second, or a quick answer looks like nothing has happened. If the first load of a root screen
  has failed, a pull repeats that load (Amendment 2).
- **Failure:** the old content stays; `ScreenOverlays.refreshError` is shown as a short message at the bottom, never as a dialog.
- **Repositories** have `refresh(): Outcome<Unit>`, the same work as after a reconnect.
- **Compose:** `PlazaScreenScaffold(refresh = viewModel.pullToRefresh(overlays, isEnabled))`. **SwiftUI:** `.plazaRefreshable(refresh)`
  on the list itself, with `model.pullToRefresh`. A message in place of a list has to scroll to be pulled:
  `Modifier.fillScrollable()`, `.plazaPullable()`.
- **Where:** the main screen (accounts, cards, savings, loans, the identity check), account history, chats, Split's groups and a
  group, subscriptions, my listings, a listing, orders and an order, a payment, a loan and an application, the identity check,
  exchange rates, trains, my tickets and an order of tickets. Not where nothing comes from the server (Budget, settings), in forms, or in a conversation.
- The marketplace feed keeps its own gesture: it is paged, and Paging has its own states for a refresh.

## Consequences
- A new screen is ~5 generated files plus six pasted lines, identical in structure on all three clients.
- Visual changes to scaffold, rows, skeletons or dialogs happen once per platform.
- `MviViewModel` grows (overlays API); every screen pays for one more `StateFlow` even when it never shows overlays.
- `core:designsystem` now knows `core:presentation` — a reason to split `core:ui` later.
