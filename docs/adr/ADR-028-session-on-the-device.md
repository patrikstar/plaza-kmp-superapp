# ADR-028: The sign-in session on the device

- **Status:** Accepted (the file is encrypted and holds the tokens since [ADR-034](ADR-034-app-session-with-the-server.md); signed out, the app starts on
  the intro since [ADR-040](ADR-040-intro-sign-up-and-demo.md); a stored session may open locked, or end, since [ADR-042](ADR-042-app-lock.md))
- **Date:** 2026-12-20
- **Refines:** [ADR-021](ADR-021-sign-in-email-password-otp.md) (the session survives a restart),
  [ADR-025](ADR-025-settings-and-typed-datastore.md) (a second typed DataStore file),
  [ADR-016](ADR-016-navigation-first-step.md) (the first screen depends on stored state)

## Context
The session lived in memory: every restart, and every process death, signed the user out. M2 keeps it on the device.
The session holds only the email for now; tokens come with the server (M6). The app must open on the right screen
without first flashing sign-in.

### Where
1. **A typed DataStore file, `session.pb`** (ADR-025's `core:datastore`) — chosen. One small object, atomic writes,
   the same Protocol Buffers format rules as Settings. Read once at start.
2. The app database — a table for one row, and the database would open before the first screen.
3. Encrypted now (Android Keystore AES-GCM, iOS Keychain) — nothing secret is stored yet; encryption comes with the
   tokens, and the iOS half can't be built while iOS builds are paused.

### What
1. **The session itself, with an empty email meaning "signed out"** — chosen over a bare "signed in" flag: one read
   answers both questions, and the tokens join the same object in M6.

### First screen
1. **The splash screen stays until the stored session is read; then the back stack starts on Home or sign-in** —
   chosen. Nothing else is read (no database, no network), so the splash lasts a few milliseconds.
2. Always start on sign-in and jump to Home once the session is read — sign-in flashes for a frame.
3. Read the file synchronously before the first frame — blocks the main thread on I/O.

## Decision
- **`feature:auth:data`**: `StoredSession` (`@ProtoNumber(1) email`, default empty) in `session.pb`. The fake backend
  (`InMemoryAuthRepository` renamed `DemoAuthRepository`) keeps its challenges in memory, as before, and writes the
  session to the file: `verifyCode` stores it, `signOut` clears it.
- **`AuthRepository.session`** becomes a `Flow<Session?>` (was a `StateFlow` whose value was known at once): its first
  value comes when the file is read.
- **`AppStart`** (`core:navigation`): `isReady` and an idempotent `start()`. `SessionAppStart` in `app:graph` reads the
  first session value and replaces the back stack with Home or sign-in, once per process, lock-free (ADR-024): a
  second `start()` (a rotated Activity) keeps the back stack the user has moved on. `isReady` turns `true` after the
  back stack is set, so the first frame is already the right screen.
- **Shell**: `PlazaApp` calls `start()` and draws nothing until `isReady` (and Settings, ADR-025).
- **Android**: the splash screen stays until `PlazaApp` calls `onReadyToDraw`, i.e. the first screen, theme and
  language are known (it was `!appStart.isReady.value` until [ADR-013](ADR-013-app-icon-and-launch-screen.md)
  Amendment 1).

## Consequences
- A restart or process death keeps the user signed in; the back stack itself still starts over on Home (restoring it
  is the next M2 step).
- The session file is not encrypted; it must be before it holds a token (M6).
- A pending one-time code doesn't survive a restart (the screen already handles a missing challenge, ADR-021).
- iOS-Compose gets the same behavior through `PlazaApp` (not run while iOS builds are paused). The SwiftUI app keeps
  its own start route until its sign-in screens exist; it gets `AppStart` in the SwiftUI catch-up.
