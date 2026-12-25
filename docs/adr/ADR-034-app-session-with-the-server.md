# ADR-034: The app's session with the server

- **Status:** Accepted (a session ends on the intro, and a demo needs no server, since [ADR-040](ADR-040-intro-sign-up-and-demo.md); inactivity
  ends it too, since [ADR-042](ADR-042-app-lock.md))
- **Date:** 2026-12-22
- **Amended by:** [ADR-048](ADR-048-the-profile-apart-from-sign-in.md): the profile deletes the user and is asked at the start; Auth keeps the session
- **Supersedes in part:** [ADR-021](ADR-021-sign-in-email-password-otp.md) (the fake backend, the demo hints on screen)
- **Refines:** [ADR-028](ADR-028-session-on-the-device.md) (tokens and encryption in the session file),
  [ADR-023](ADR-023-exchange-rates-and-network-client.md) (a second HTTP client),
  [ADR-033](ADR-033-accounts-and-sessions.md) (the app's side of it)

## Context
The server can sign users in (ADR-033); the app still played it itself. The first sign-in now needs the server. After it
the account stays on the phone and works offline. The server is the source of truth, so what the phone keeps is a copy.

### Whose data is on the phone
1. **Sign-out erases it, the next sign-in loads it again** — chosen. A phone handed over has nothing of the previous user.
2. A database file per user — keeps everything for a quick return, and everything on the phone after a sign-out.

### Where the tokens live
1. **The whole session file, encrypted with a key from the device's key storage** — chosen. One file, one read at start.
2. `EncryptedSharedPreferences` — deprecated, Android only.
3. The Keychain / Keystore as storage — the Keystore keeps keys, not data.

### Refreshing
1. **Ktor's `Auth` plugin over our storage** — chosen: it repeats the request and lets requests that fail together share
   one refresh.
2. Refresh ahead of time, by the token's lifetime — trusts the phone's clock and still has to handle a 401.

## Decision
- **Two HTTP clients, one engine.** `HttpClient` stays for third-party APIs. `ServerClient` (`core:network`) is our server
  as the signed-in user, a type of its own: a feature asks for it and gets refreshed tokens for free, and the token can't
  go to another host, not even in answer to its 401.
- **`ServerAuthRepository`** replaces the fake. `SessionStore` keeps the tokens and swaps them. Only
  `auth.session.expired`, `auth.session.revoked` and `auth.token.invalid` from a refresh end the session; without a
  connection the user stays signed in.
- **Errors:** `networkCall` takes the `code` from our Problem Details; other answers still go by their status.
- **Encryption** (`deviceFileCipher`): AES-256-GCM with an Android Keystore key; on iOS a P-256 key in the Keychain (ECIES
  with AES-GCM). A file that can't be decrypted counts as signed out, which also moves installs from the fake to the
  server.
- **Sign-out** asks first, forgets the session, then empties every table (`LocalUserData`). It works offline. Theme,
  language and default currency are the device's and stay.
- **When the server ends the session** the app opens sign-in, but the data stays: the file remembers whose it is. The same
  user finds it again; anybody else starts with an empty database.
- **`SessionWatch`** (`app:graph`) leads to sign-in whenever the session ends, and asks for the profile when the app
  starts signed in: that is how it learns that the session ended while it was closed.
- **Demo data** of a mini-app is added when its table says it is missing, not once per process: the database can be
  emptied while the app runs.
- **Registration** is a form of its own (`AuthRoute.SignUp`) in front of the same code screen. The app checks the server's
  limits before sending (`SignUpRules`; `AccountRules` is the domain's copy, compared by a test).
- **Deleting the account** is Auth's screen, opened from Settings (`OpenDeleteAccount`). Typing the password is the
  confirmation. After the server's answer the app does what sign-out does.
- **Address:** `plaza.serverUrl` on Android, `http://localhost:8080` by default. Plain HTTP is allowed in debug builds
  only, and only to `localhost`.

## Consequences
- **Signing in needs a running server.** Until one is deployed, a release build can't sign in.
- Until a mini-app syncs, a sign-out loses its data for good; the dialog says so. Chat is the first that comes back
  ([ADR-035](ADR-035-chat-between-accounts.md)).
- iOS-Compose gets the same through shared code; not run while iOS is paused. SwiftUI has the sign-in screens since 2026-12-24.
