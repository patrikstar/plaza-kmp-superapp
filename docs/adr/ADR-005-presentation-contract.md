# ADR-005: Presentation contract (MVI), effects & navigation calls

- **Status:** Accepted
- **Date:** 2026-12-09

## Context
Shared ViewModels serve Compose (Android, iOS) and SwiftUI (iOS). The contract must be simple to consume from Swift, testable, and fit a super app with cross-feature navigation and deep links.

## Decision
### Own minimal base class
`core:presentation` provides a small in-house `MviViewModel<State, Intent, Effect>` built on the official multiplatform `androidx.lifecycle.ViewModel`:
- `state: StateFlow<State>` — single immutable `data class` per screen;
- `onIntent(intent: Intent)` — `sealed interface` of user actions;
- `effects: Flow<Effect>` — one-off UI effects;
- helpers: `reduce { copy(...) }`, `emit(effect)`.
- `overlays: StateFlow<ScreenOverlays>` — blocking loading and dialogs, see ADR-017.
No third-party MVI library (Orbit/FlowMVI/MVIKotlin rejected: learning value of owning every line, full control of the Swift surface).

### Effects — for transient UI only
Snackbars/toasts, haptics, share sheet, etc. Implemented with `Channel(UNLIMITED).receiveAsFlow()` and `trySend` (not `SharedFlow`: a Channel keeps events while no collector is active; ADR-017).
Collection rules (encapsulated in helpers, not repeated per screen):
- Compose: `ObserveEffects` helper — `repeatOnLifecycle(STARTED)` + `Dispatchers.Main.immediate`.
- SwiftUI: collected in `.task {}` of the screen (lives while the view is on screen).

### Navigation — not an effect
ViewModels call a shared `Navigator` (`core:navigation`), e.g. `navigator.navigate(SplitRoute.GroupDetails(id))`. The back stack is shared state; Compose (Navigation 3 `NavDisplay`) and SwiftUI (`NavigationStack(path:)`) render the same stack. System back (predictive back / iOS swipe-back) must be written back to the Navigator. Details: ADR-008.

Rationale: navigation logic written once; deep links, push and server-driven home can navigate without UI; cross-mini-app navigation via route keys from `api` modules; simpler tests (fake Navigator records calls).

### Swift-facing rules
- Sealed intents/effects with simple payloads → exhaustive Swift enums via SKIE `onEnum(of:)`.
- Generic type parameters of the base class: **verified 2026-12-11** (Kotlin 2.4.20 + SKIE 0.10.15) — Swift sees `GroupsViewModel.state` as a typed `GroupsUiState` flow, `effects` works with `onEnum(of:)`, `onIntent(intent:)` takes `GroupsIntent`. No per-ViewModel re-declarations needed.
- iOS lifecycle: the SwiftUI wrapper (`@Observable` model) owns a per-screen `ScreenViewModelStore` (umbrella/shared) and clears it on `deinit` (triggers `onCleared`, cancels `viewModelScope`). Needed because `ViewModel.clear()` is internal to AndroidX. Typed factories (`ViewModels.shared.groups(store:)`) hide Koin from Swift. State/effects are collected with `for await` inside `.task {}`.

## Consequences
- Two streams per screen (state + effects) — acceptable, hidden behind helpers.
- Navigator needs two-way sync with platform back gestures.
- Switching to/from effect-based navigation later is local (replace navigator calls with effects).
