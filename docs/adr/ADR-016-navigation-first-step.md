# ADR-016: Navigation, first step (single back stack)

- **Status:** Accepted (still one back stack after the shell: [ADR-022](ADR-022-super-app-home-and-mini-app-registry.md))
- **Date:** 2026-12-13
- **Refines:** [ADR-008](ADR-008-navigation.md) (target design stays; this is the first implementation slice)

## Context
Split got its second screen (group details), so the apps need navigation. ADR-008 describes the full target:
tabs with their own back stacks, a root stack for full-screen flows, an app shell with a mini-app registry,
feature `api` modules for public routes, deep links. With one feature and two screens, most of that would be
code without a user. The risky part of ADR-008 — keeping SwiftUI's `NavigationStack` in sync with a shared
Kotlin navigator — needs to be validated now, on a real screen.

Options considered:
1. **Full ADR-008 now** (tabs, root stack, shell, `feature/split/api`) — faithful, but a lot of speculative code.
2. **Lean shared Navigator** with one back stack — chosen.
3. **No shared navigator**: ViewModels emit "navigate" effects, each platform navigates on its own — simplest,
   but contradicts ADR-005/008 and leaves nothing to share or test.

Route type:
- **Own `Route` marker interface** in `core:navigation` — chosen.
- Navigation 3 `NavKey` in presentation — closer to official samples, but puts an androidx type into presentation
  modules and into the Swift header.

## Decision
### `core:navigation` (pure Kotlin, exported to Swift)
- `interface Route` — marker; implementations are `data class` / `data object` with simple payloads (ids).
- `class Navigator(startRoute)` — `backStack: StateFlow<List<Route>>` (never empty), `navigate(route)`
  (ignores a route equal to the current top), `back(): Boolean`, `replaceAll(stack)`, `sync(stack)` (platform
  already changed the stack, e.g. SwiftUI swipe-back; an empty stack is ignored).
- One instance per app: each assembler registers `single<Navigator> { create(::appNavigator) }` with the start
  route (`SplitRoute.Groups` until the shell exists).

### Routes
- `SplitRoute` (`Groups`, `GroupDetails(groupId)`) is a **public sealed interface** in `feature/split/presentation`.
  ADR-008 planned internal routes for screens nobody else opens; SwiftUI maps routes to views in Swift, so they
  must be exported. Cross-feature navigation will still go through a feature `api` module when it is needed.
- ViewModels navigate (`GroupsViewModel` → `navigator.navigate(SplitRoute.GroupDetails(id))`); navigation is not
  an effect (ADR-005). `GroupsEffect` is empty for now.

### Compose (Android + iOS-Compose): `app/shell`
- `PlazaApp(entries)` = `PlazaTheme` + Navigation 3 `NavDisplay` over `navigator.backStack`, `onBack` →
  `navigator.back()`. Entry decorators: saveable state holder + ViewModelStore per entry
  (`lifecycle-viewmodel-navigation3`), so `koinViewModel()` is scoped to the back stack entry.
- Features register screens with `EntryProviderScope<Route>.splitEntries()` in their `ui` module; assemblers
  (`MainActivity`, `MainViewController`) pass `{ splitEntries() }`, so the shell depends on no feature.
- Libraries: `org.jetbrains.androidx.navigation3:navigation3-ui` 1.2.0,
  `org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-navigation3` 2.11.0 (latest stable, checked 2026-12-13).

### SwiftUI
- `AppRouter` (`@Observable`) mirrors the Kotlin stack into `root` + `path` for one `NavigationStack(path:)`;
  user-driven pops write `path` → `navigator.sync(stack:)`. Kotlin routes are wrapped in `RouteKey: Hashable`
  (Kotlin `equals`/`hashCode` are exported as `isEqual`/`hash`).
- Each feature maps its routes in Swift (`SplitDestination`, exhaustive `switch onEnum(of:)`).
- Screen models are created lazily in `.task` (`@State var model: …?`): NavigationStack re-creates destination
  structs often, and an eager `@State` initializer would create throwaway Kotlin ViewModels.

### ViewModels with arguments
- Runtime arguments use Koin `@InjectedParam` (`koin-annotations`), passed with `parametersOf(...)`:
  Compose `koinViewModel { parametersOf(groupId) }`, Swift `ViewModels.shared.groupDetails(store:groupId:)`.

### Deferred (unchanged target from ADR-008)
- Tabs and the root stack (with the second mini-app / auth).
- Android process-death restoration of the stack: needs `@Serializable` routes and a polymorphic
  `SerializersModule`. Today the stack survives configuration changes (Koin `single`) but not process death —
  the app restarts on the groups list.
- Deep links, presentation styles (sheet vs push), feature `api` modules.

## Consequences
- Navigation logic is plain Kotlin and unit-tested (`NavigatorTest`, ViewModel tests assert on the back stack).
- A missing Compose `entry<…>` fails at runtime; a missing SwiftUI case fails at compile time.
- Adding tabs later changes `Navigator` internals and the two renderers, not feature code.
