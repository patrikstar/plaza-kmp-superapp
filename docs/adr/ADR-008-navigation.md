# ADR-008: Navigation

- **Status:** Accepted (to be revisited after the first runnable prototype). First implementation step: [ADR-016](ADR-016-navigation-first-step.md)
- **Date:** 2026-12-09

## Context
ADR-005 moved navigation out of ViewModels into a shared `Navigator`. Plaza is a super app with a tabbed shell and many modules; mini-apps must navigate to each other without knowing implementations. Status (Dec 2026): Jetpack Navigation 3 is stable (1.0); Compose Multiplatform supports Navigation 3 on Android and iOS since CMP 1.10.

## Decision
### Granular, feature-owned navigation
Each feature owns **all** of its navigation; the shell and `core:navigation` only provide infrastructure:

| Piece | Lives in |
|---|---|
| Public routes (entry points other features may open) | feature `api` |
| Internal routes (screens nobody else opens) | feature `presentation` (`internal`) |
| Semantic navigation facade, e.g. `SplitNavigation.openGroup(id)` | feature `presentation`, built on core `Navigator` |
| Compose screen registrations (`entry<Route> { … }`) | feature `ui` |
| SwiftUI destinations (`Route → View` mapping) | feature folder/package in the iOS project |
| Deep-link patterns for the feature | feature `presentation`, registered via Koin |

- `core:navigation`: `Navigator`, `NavigationState`, tab model, deep-link dispatcher, registration interfaces.
- Shell (`app/shell`): tab host + mini-app registry only; knows no concrete screens or routes.

### Routes
- `@Serializable sealed interface XxxRoute : NavKey` with simple payloads (ids, not objects).
- Cross-feature navigation uses only routes from the target feature's `api`.

### Navigator (`core:navigation`)
- Owns the navigation state in shared code as `StateFlow<NavigationState>`:
  - **tabs with separate back stacks** (`Plaza`, `Activity`, `Profile`) + current tab;
  - a **root stack above the tabs** for full-screen flows (auth, onboarding, modal flows).
- Operations: `navigate(route)`, `back()`, `selectTab(tab)`, `replaceAll(...)`, `sync(...)`.
- Tab behaviour: tab stacks are preserved on switch; re-selecting the active tab pops to root; Android system back at a tab root → start tab first, then exit.
- Single instance per app (Koin `single`).

### Rendering
- **Compose (Android & iOS-Compose):** Navigation 3 `NavDisplay`; entries collected from all features via Koin (`getAll<...>()`). Predictive back → `navigator.back()`.
- **SwiftUI:** `@Observable` router mirrors each tab's stack into `TabView` + `NavigationStack(path:)`; each feature provides its own `Route → View` builder; swipe-back → `navigator.sync(...)`.
- **Deep links:** URL → dispatcher asks registered feature handlers → list of routes → `navigator.replaceAll(...)`.
- **Android process death:** navigation state persisted in `SavedState` (routes are `@Serializable`).

## Consequences
- Adding/removing a feature touches no navigation code outside the feature (plus one DI line in assemblers).
- Navigation logic is unit-testable per feature.
- SwiftUI two-way sync is the riskiest part — validate on the first prototype.
- Presentation style (push vs sheet) needs route metadata — designed with the first modal flow.
