# ADR-018: Modal routes (sheets) and Add expense

- **Status:** Accepted (remainder rule of the equal split replaced by [ADR-019](ADR-019-unequal-splits-and-allocation.md))
- **Date:** 2026-12-13
- **Refines:** [ADR-016](ADR-016-navigation-first-step.md) (presentation styles were deferred there),
  [ADR-017](ADR-017-screen-template-and-ui-patterns.md) (first form screen)
- **Amended by:** [ADR-054](ADR-054-bank-payments-in-split.md): the form opens filled in from a payment of the bank

## Context
Split needs its first write flow: adding an expense to a group. On both platforms this is a sheet over the group,
not a pushed screen — the user stays "in" the group and returns to it. ADR-016 left presentation styles (sheet vs
push) for later; the shared `Navigator` has one back stack and both renderers push every route.

The form also brings the first rules that must be identical on three clients: parsing typed amounts, validating
the form, and splitting an amount in minor units without losing a kopiyka.

## Decision
### 1. `ModalRoute` — a marker on the route, one back stack
`interface ModalRoute : Route` in `core:navigation`. A modal route is an ordinary entry of the same list:
`navigate` opens it, `back` closes it, the screens below stay. Only the renderers read the marker.

Options considered:
1. **Marker interface on the route** — chosen. The presentation style is a property of the destination, decided
   once, visible in both renderers, testable in plain Kotlin.
2. A second stack (`modalStack`) in `Navigator` — models sheets explicitly, but every operation (`back`, `sync`,
   `replaceAll`) would have to know which stack it changes; ADR-008's root/tab stacks will bring that anyway.
3. Per-platform decisions (Compose metadata in `splitEntries()`, a Swift switch) — two places to keep in sync.

### 2. Compose: a Navigation 3 scene strategy
`ModalSheetSceneStrategy` (`app/shell`) returns an `OverlayScene` when the top entry is modal: the entry is rendered
in a Material 3 `ModalBottomSheet` (fully expanded, design-system colors) over the previous entries.
- Navigation 3 entries don't expose their key, so `PlazaApp` wraps the feature entry provider and adds the strategy's
  metadata to entries whose route is a `ModalRoute`. Features register modal screens like any other
  (`entry<SplitRoute.AddExpense> { … }`).
- Swipe down, scrim tap and system back call `onDismissRequest` → `navigator.back()`. When the Navigator pops the
  entry (Save, Cancel), `OverlayScene.onRemove` hides the sheet with its animation first.
- A modal over a modal works: overlaid entries are resolved by the strategies again.
- The sheet's content starts with the design-system `PlazaSheetHeader`: Cancel at the start, the title centered on
  the sheet (not between the actions), Save as the primary text action at the end — the twin of the SwiftUI sheet's
  inline title with cancellation / confirmation toolbar items. Save is in the header, not at the bottom of the form,
  so it stays visible above the keyboard.
- navigation3-ui 1.2.0 (unchanged); `rememberBottomSheetState(Hidden, {Hidden, Expanded})` instead of the deprecated
  `rememberModalBottomSheetState(skipPartiallyExpanded = true)`.

### 3. SwiftUI: `.sheet(item:)` from `AppRouter`
`AppRouter` splits the Kotlin stack into `root`, `path` (pushed) and `sheet` (a `ModalRoute` on top).
`RootView` presents `sheet` with `.sheet(item:)`; a swipe-down writes `nil` → `navigator.sync(stack:)`, like a
swipe-back. The sheet view brings its own `NavigationStack` for the title and Cancel / Save.
Limitation: one modal on top. A modal deeper in the stack (sheet over sheet, push inside a sheet) is not rendered
yet; the Kotlin model allows it, SwiftUI will need nested presenters.

### 4. Add expense
- Route: `SplitRoute.AddExpense(groupId) : SplitRoute, ModalRoute`. Opened from the group screen (Compose: floating
  `PlazaButton`, new `floatingActionButton` slot of `PlazaScreenScaffold`; SwiftUI: toolbar "+" button) through
  `GroupDetailsIntent.AddExpenseClicked` → `navigator.navigate(...)`.
- Form: title (required, trimmed, ≤ 60 chars), amount, payer (one member, default me), participants (default all,
  at least one). Equal split only; shares come later.
- **Validation in the ViewModel** (shared by three clients). Errors are enums with ADR-009 field codes
  (`TitleError`, `AmountInputError`, `ParticipantsError`); the UIs localize them. Errors appear once a field was
  edited (or Save was attempted); `canSave` reflects real validity from the start, so Save is disabled until valid.
- **`AmountParser` in `core:presentation`** (next to `MoneyFormatter`, its inverse; reusable by the next money forms):
  `,` or `.` as decimal separator, spaces / no-break / narrow / thin spaces as group separators, at most
  `Currency.fractionDigits` fraction digits, result > 0, overflow-checked integer math to `Long` minor units.
- **`EqualSplit` in domain**: everyone gets `amount / n`; the remainder (< n minor units) goes to the payer if they
  take part, otherwise to the first participant. Deterministic, so all clients and the future server agree.
  `myBalance(members, expenses)` derives my balance from expenses with it.
- **Write path:** `GroupRepository.addExpense(groupId, NewExpense)`, called directly by the ViewModel inside
  `launchWithLoading` (no use case: nothing between form and repository, ADR-003). Success → `navigator.back()`;
  failure → general error dialog, the sheet stays open. `InMemoryGroupRepository` puts the new expense first and
  recomputes `myBalance` from all expenses, so the group screen and the groups list update by observation.
- `Expense` gets `participants`; sample expenses are shared by all members, so sample balances are unchanged.
- **No `SavedStateHandle` yet** (ADR-017 §5 asked to decide with this form): the form survives configuration changes
  (ViewModel) but not process death — the same limit as the back stack itself (ADR-016). Both get restored together
  when routes become serializable; a `SavedStateHandle` for the form alone would reopen a sheet that no longer exists.
- SwiftUI text fields keep local `@State` text and send each change as an intent: binding them to the asynchronously
  mirrored Kotlin state makes `TextField` drop characters.
- New design-system component: `PlazaTextField` (Compose, in the catalog). SwiftUI uses the system `Form`.

## Consequences
- Any future sheet (settle up, edit expense, pickers) is one `ModalRoute` on its route — no renderer changes.
- Money input rules live once, in Kotlin, with unit tests; the three UIs only render error cases.
- SwiftUI supports only one modal at the top until nested presentation is needed.
- Form input is lost on process death (Android) — accepted until stack restoration (ADR-016 deferred list).
