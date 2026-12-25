# ADR-048: The profile apart from sign-in

- **Status:** Accepted
- **Date:** 2026-12-25
- **Amends:** [ADR-045](ADR-045-tabs-and-account-page.md) (the account page is the profile page and has a feature of its own),
  [ADR-044](ADR-044-country-of-residence.md) and [ADR-033](ADR-033-accounts-and-sessions.md) (the profile's contract),
  [ADR-034](ADR-034-app-session-with-the-server.md) (who deletes the user, who asks for the profile)
- **Refines:** [ADR-004](ADR-004-module-map.md)

## Context
"Account" meant two things: the user's own page in the bar at the bottom, and an account in the bank. With accounts as a module
of their own (ADR-047) both words met on one screen. The page and the personal data also lived in Auth, which is about getting
in: passwords, codes, tokens.

### Where the profile lives
1. **`feature/profile`, which knows `auth:api`** — chosen. Dependencies go one way, and Auth is only about the session.
2. Only new names, the code stays in Auth: less to move, but Auth keeps two jobs.
3. Auth knows the profile, because sign-up asks for the same data: the way in would depend on a page that opens after it.

## Decision
```
profile ──► auth:api
```
- **An account is an account in the bank.** The user has a profile: the tab, "Delete profile", the names in the code. Only the way in
  keeps the usual words, "Create an account".
- **`profile`** has the page, the sheets that change one part, and the deletion: `contract`, `domain`, `data`, `presentation`, `ui`.
  `ProfileRoute`, `ProfileTab` (id `profile`).
- **`auth:api` has `UserSession`**: who is signed in, `updateUser` and `signOut`. `AuthRepository` is one. The profile tells the
  session about a new name or country, because those have to work offline.
- **Deleting** is a request of the profile's API; after the server's answer the profile asks Auth to sign out, which erases the
  device.
- **`SessionWatch`** asks `ProfileRepository.refresh()` when the app starts signed in.
- **What a person says about themselves** is asked at sign-up and changed in the profile, with the same rules, errors, fields and words:
  `PersonRules` (`shared:kernel`, the server uses it too), `core.presentation.person`, and `PersonFields` in `core:designsystem`.
- **The server is one module as before**, `server/auth`: one table, and the deletion ends the sessions in the same transaction. It
  implements both contracts. Addresses and error codes haven't changed.
- **A new session's answer** has only what the app keeps (`SignedInUser`: id, name, email, country). It is still called `profile` in
  the JSON, so an older app reads it.

## Consequences
- One more feature with five modules, for one tab. In return neither feature has to change for the other's sake.
- iOS-Compose gets it through shared code. The SwiftUI screens moved to `Profile/`, with new names and texts. Neither was built when
  this was written.
