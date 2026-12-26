# ADR-045: Tabs at the bottom and the account page

- **Status:** Accepted (Amendment 1: tabs in SwiftUI, 2026-12-24)
- **Date:** 2026-12-23
- **Amended by:** [ADR-048](ADR-048-the-profile-apart-from-sign-in.md): the account page is the profile page, in `feature/profile`; `ProfileRoute`, `ProfileTab`
- **Amended by:** [ADR-052](ADR-052-subscriptions.md): a mini-app's icon can have a number again (`MiniAppBadge`)
- **Amends:** [ADR-041](ADR-041-banking-is-the-main-screen.md) (Banking is now the first tab; Chat is no icon on it any more;
  the header opens the account page), [ADR-022](ADR-022-super-app-home-and-mini-app-registry.md) (badges are the tabs' now),
  [ADR-031](ADR-031-chat-outbox-and-simulated-people.md) (Chat is a tab, not a mini-app)
- **Refines:** [ADR-008](ADR-008-navigation.md) (tabs), [ADR-016](ADR-016-navigation-first-step.md) (one stack stays),
  [ADR-017](ADR-017-screen-template-and-ui-patterns.md) (app bars), [ADR-025](ADR-025-settings-and-typed-datastore.md) and
  [ADR-034](ADR-034-app-session-with-the-server.md) (where Settings, sign-out and account deletion are)

## Context
Chat was one of five icons under the accounts, and Settings was behind the greeting, where nobody looks for it. The user's own
data had no page at all. ADR-041 turned tabs down because `Navigator` and the shell would have to be rebuilt.

### Where the bar is
1. **On the four root screens only; what they open covers it** — chosen. A conversation has its message field at the bottom, a
   form its button. One back stack is enough.
2. On every screen, with a back stack for each tab: a tab remembers where it was, but two bars meet at the bottom, and
   `Navigator`, `AppStart` and every `replaceAll` have to know the tabs.

### Transfer and Send
1. **Right under the accounts, scrolling with them** — chosen. They are next to the money they move.
2. Above the bar, always there: two bars take a fifth of the screen.

### Changing the account's data
1. **A tap on a row opens a sheet with that one field** — chosen.
2. A form with everything: more to read and to check for one change.

## Decision
### Tabs
- **Home (Banking), Chat, Account, Settings.** A feature binds an `AppTab` (`core:navigation`: id, route, order, count) in Koin
  and has a `TabAppearance` in its `ui`; the assemblers pass those to `PlazaApp(tabs = …)`. Like mini-apps, but the shell shows
  them, so no feature knows the others.
- **`Navigator.selectTab(route)`** leaves the first screen of the stack and puts the tab over it: `[Home, Chats]`. Back
  from a tab leads to Home, and from Home out of the app. Home keeps its state, the other tabs start fresh.
- **The shell draws the bar under each tab's entry**, not around `NavDisplay`: an inner screen slides over the bar, and
  sheets cover it. Between two tabs nothing moves.
- **Signed out there is no bar.** The intro opens the same Settings, as a screen with a back arrow.
- `MiniAppBadge` is gone: only Chat had one, and its unread count is now `AppTab.count`.
- Tabs use the `Centered` app bar without a back arrow, and show a failed load inline like any root screen.

### Account page
- **`AuthRoute.Account`**, because the session and the profile are Auth's. The state of the identity check comes through
  `IdentityState`, which the app graph implements: Auth knows no mini-app.
- **It shows the name, the email, the state of the check, and the profile of [ADR-044](ADR-044-country-of-residence.md).** The
  profile is on the server only: without it the page still has the name and the email from the session, and a "Try again".
- **`AuthRoute.EditProfile(part)`** is a sheet for a `ProfilePart`: the name (both names at once), the date of birth, the country or
  the phone. The server decides what is editable; anything else has a lock and doesn't open. The sheet closes when the
  server has the change. The email never changes here, so it has neither an arrow nor a lock.
- Signing out and deleting the account moved here from Settings. A demo can only be left.

### Settings
- One row for each setting with its value; a tap opens the choices in a sheet. Three open lists of radio buttons filled the
  screen and pushed the app lock below its edge.

## Consequences
- Settings, chats and the account are one tap away from Home, but not from an inner screen.
- A tab forgets its scroll position when another one is chosen. If that hurts, `Navigator` gets a stack per tab.
- Android; iOS-Compose gets it through shared code, not built while iOS is paused.

## Amendment 1 (2026-12-24): tabs in SwiftUI

### Options
1. **The system's `TabView` with a `NavigationStack` in each tab, over the one Kotlin stack** — chosen. The bar looks and behaves
   like in any other iOS app of the same iOS version, and VoiceOver knows it.
2. Our own bar under each root screen, as in Compose: the same animation as on Android, and a bar that looks foreign on iOS.

### Decision
- `AppRouter` takes the Kotlin stack apart: `[Home, Chats, Chat(id)]` becomes the selected tab `Chats` and its path `[Chat(id)]`.
  A tap on a tab is `Navigator.selectTab`, so the rules above are the same: only the selected tab has screens above it.
- An inner screen hides the bar, as on Android. Many iOS apps keep it; here a form's button and a conversation's field are at
  the bottom.
- Signed out there is one `NavigationStack` and no `TabView`.
- iOS has no Back on a tab's root, so nothing leads from there to Home but its tab.
