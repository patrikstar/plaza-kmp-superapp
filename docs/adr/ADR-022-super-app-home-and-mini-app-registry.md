# ADR-022: Super-app Home and the mini-app registry

- **Status:** Accepted; Home replaced by Banking as the main screen: [ADR-041](ADR-041-banking-is-the-main-screen.md)
- **Date:** 2026-12-19
- **Refines:** [ADR-004](ADR-004-module-map.md) (mini-app vs feature, `api` modules),
  [ADR-007](ADR-007-dependency-injection.md) (mini-app registry), [ADR-008](ADR-008-navigation.md) (tabs),
  [ADR-016](ADR-016-navigation-first-step.md) (single back stack), [ADR-021](ADR-021-sign-in-email-password-otp.md)
  (where sign-in leads)

## Context
M3 turns Plaza into a super app: a shell that hosts several mini-apps. Split is the only one so far; Exchange rates
comes next (ADR-023). ADR-008 targets bottom tabs (`Plaza`, `Activity`, `Profile`) with a back stack per tab and a
mini-app registry; ADR-004 says a mini-app registers a `MiniApp` (icon, title, entry point) through its `api`
module. With two mini-apps and no Activity or Profile content yet, most of that would have no user.

Options considered for the shell:
1. **Bottom tabs with a back stack per tab** (ADR-008 target) — the full design, but `Navigator` becomes a set of
   stacks, and two of the three tabs would be empty.
2. **Home with mini-app tiles, one back stack** — chosen: one screen, the `Navigator` of ADR-016 unchanged.
   Tabs come when a second top-level destination has content (Settings, M3; Activity later).

Where a mini-app describes itself:
- **Kotlin only** (title as a string, icon as a name) — one place, but a title fixed in Kotlin can't follow the
  runtime language switch (ADR-009), and an icon name means a lookup table in every UI anyway.
- **UI only** (each UI keeps a list of tiles with their routes) — no shared registry, so ordering, deep links and
  the SwiftUI client would each need their own list.
- **Split: shared `MiniApp` (id, entry route, order) + an appearance per UI** — chosen. Shared Kotlin owns what
  the mini-app *is*; each UI toolkit owns how it *looks*, as it already does for screens.

## Decision
### Shared Kotlin
- `core:navigation`: `interface MiniApp { id, entryRoute, order }`. `id` is stable (never renamed once released):
  the key of the tile's appearance in each UI, and later of deep links.
- Each mini-app has an `object XxxMiniApp : MiniApp` next to its routes (`feature/<f>/presentation/navigation`)
  and binds it in its presentation Koin module: `single { SplitMiniApp } bind MiniApp::class` (an object has no
  constructor for the compiler plugin's `single<T>()`).
- `feature/home` is a **platform feature** (no `MiniApp` of its own): `HomeRoute.Home` and `HomeViewModel`, which
  takes `List<MiniApp>` (the Koin compiler plugin resolves it with `getAll()`), shows them ordered by `order` and
  navigates to the tapped one's `entryRoute`. Two mini-apps with one id fail at start.
- `app:graph`: `PostSignInNavigation` opens `HomeRoute.Home` (was `SplitRoute.Groups`, ADR-021). The start route
  stays `AuthRoute.SignIn`.

### Compose (Android + iOS-Compose)
- `core:designsystem`: `MiniAppAppearance(id, title: StringResource, icon: DrawableResource)` and the `MiniAppTile`
  component. Icons are Material Symbols vector drawables in the feature's `composeResources`.
- Each mini-app's `ui` module exposes its appearance (`splitMiniAppAppearance`); the assemblers pass them to
  `homeEntries(appearances = …)`, the same way they pass screen entries. Home renders a grid of tiles; a
  mini-app without an appearance crashes with a clear message, like a missing `entry<…>`.
- A mini-app's entry screen is no longer the root: it gets a back arrow (`GroupsIntent.BackClicked`).

### Deviations from ADR-004
- **No `api` modules yet.** `MiniApp` objects live in `presentation`, next to the routes (ADR-016 made routes
  public in `presentation` for SwiftUI). An `api` module appears when one feature first opens another's screen.
- **`app:shell` stays the Navigation 3 host** (`PlazaApp`); Home is a feature, because its ViewModel must be pure
  Kotlin for the SwiftUI client, and `app:shell` is a Compose module.

### SwiftUI
Deferred (Android-first since 2026-12-18): the SwiftUI app keeps Split as its root; Home joins the SwiftUI
catch-up list in the ROADMAP.

## Consequences
- A new mini-app = its modules + one `MiniApp` binding + one appearance passed by the assemblers. Home, the shell
  and `core:navigation` don't change.
- Tabs (ADR-008) are postponed, not dropped: when they come, Home becomes the first tab's root and `MiniApp` stays.
- The title and icon live in two places per mini-app (Compose resources, later Swift assets), tied by `id`.
