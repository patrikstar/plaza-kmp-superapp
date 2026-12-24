# ADR-040: The intro, a longer sign-up and a demo

- **Status:** Accepted (sign-up also asks for the country of residence, and phone numbers follow it: [ADR-044](ADR-044-country-of-residence.md))
- **Date:** 2026-12-22
- **Amends:** [ADR-021](ADR-021-sign-in-email-password-otp.md) (the first screen), [ADR-033](ADR-033-accounts-and-sessions.md)
  (what an account knows about its person)
- **Refines:** [ADR-034](ADR-034-app-session-with-the-server.md), [ADR-037](ADR-037-identity-check-and-first-account.md),
  [ADR-025](ADR-025-settings-and-typed-datastore.md) (Settings without an account)

## Context
The app opened on a login form: nobody without an account and a running server could see what is behind it. Someone who
only wants a look needs a way in, and someone new should get from "Sign up" to a bank account in one go.

### Where the demo's data lives
1. **In the app, as answers of our server** — chosen. The app's requests go to `InAppDemoServer` instead of the network, so
   repositories, sync and database run as they are, and the demo shows the real app. It works offline and in a release
   build. The server's rules exist a second time, simplified.
2. A shared demo account on the server: needs the server, and every visitor sees what the others did.
3. Demo repositories next to the real ones: every feature would have two implementations, and the demo would show the
   other one.

## Decision
### Intro
- `AuthRoute.Intro` is the root while signed out: log in, sign up, view the demo, and Home's gear. `SignIn` and `SignUp` open
  on top of it and replace each other, so Back from either returns to it.
- Settings opened from there has no "Sign out" and no "Delete account" (`CurrentAccount`, implemented by the graph).

### Sign-up
- It asks for the first and last name, the date of birth, a phone number, an email and a password. People are at least 18,
  as for the identity check. The phone number is international; spaces, hyphens and brackets are dropped. It isn't
  confirmed and nothing uses it yet.
- The server keeps the person with the account. Others see the full name.
- After the code from the email a new account opens the identity check over Home: Back leaves it for later.
- The identity check starts with the name and date of birth (`RegisteredPersons`). A name that isn't in Latin letters is left
  out: only the person knows how their document spells it.

### Demo
- `AuthRepository.startDemo()` erases the device's data, fills Split and Budget, which have no server yet (`LocalDemoData`), and
  starts a session with `isDemo`. It opens what sign-in opens, whatever that will be.
- **Only Auth's data layer knows:** `ServerClient.http` and the live connection lead to `DemoServer` while the session is a demo.
- **Nothing stays.** The session is in memory: leaving the demo or closing the app ends it. What a closed app leaves in the
  database belongs to nobody and is erased before the next session.
- When the data of someone whose session has ended is still on the device, the demo asks before it erases it.
- The bank has three accounts with cards and four months of history, also card payments, which the real bank doesn't have
  yet: `TransactionResponse` got `cardId` and `categoryKey` for them. Payments settle after 3 seconds and need no code. People in Chat
  read, type and answer. The identity check is passed.
- `ktor-client-mock` is in the app: its engine is made for tests, but it is exactly an engine without a network, and
  writing our own would need Ktor's internal API.

## Consequences
- **Server and app go together:** an older app can't register with the new server. Accounts from before keep their name
  and have no personal data; their identity check starts empty.
- A new endpoint that a screen needs also needs an answer in `app/demo`, or that screen fails in the demo.
- The demo's texts are English only. Exchange rates still come from the internet.
- Android; iOS-Compose gets it through shared code, not built while iOS is paused. SwiftUI has all of it since 2026-12-24.
