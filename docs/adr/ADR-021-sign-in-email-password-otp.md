# ADR-021: Sign-in with email, password and a one-time code

- **Status:** Accepted (the session is kept on the device since [ADR-028](ADR-028-session-on-the-device.md); the server
  replaced the fake backend and the demo hints, [ADR-034](ADR-034-app-session-with-the-server.md); the first screen is an intro since [ADR-040](ADR-040-intro-sign-up-and-demo.md);
  a PIN is offered after sign-in since [ADR-042](ADR-042-app-lock.md); passwords are saved by the phone,
  see "Amendment 1"; a forgotten password can be reset since [ADR-043](ADR-043-password-reset.md))
- **Date:** 2026-12-19
- **Amends:** [ADR-001](ADR-001-product-scope.md) (auth: passwordless → email + password + one-time code),
  [ADR-009](ADR-009-error-handling.md) (`auth.credentials.invalid`)
- **Refines:** [ADR-004](ADR-004-module-map.md) (`feature/auth` as a platform feature)

## Context
ADR-001 planned passwordless sign-in for M6: an email, a one-time code printed to the server log, then JWT access +
rotating refresh tokens. The sign-in UI is wanted now, before the server, and as two factors: email and password,
then a one-time code. A fintech app with a second factor is also the more realistic showcase.

Questions this answers: what the sign-in flow is, where it lives in a super app, how it works without a backend, and
how the app gets from sign-in to the first mini-app without auth knowing it.

Options considered for the flow:
1. **Email + password, then a one-time code (second factor)** — chosen.
2. **Passwordless: email, then a one-time code** (ADR-001 as written) — one step less, but no password handling
   (masking, autofill, "wrong email or password") to show.

Options for the place:
1. **`feature/auth`, a platform feature next to the mini-apps** (ADR-004 already lists it) — chosen.
2. Inside Split — rejected: sign-in belongs to the whole super app, every mini-app comes after it.

## Decision
### Flow
- `AuthRoute.SignIn` (root while signed out) → `AuthRoute.VerifyCode(challengeId)` → home. A successful code
  **replaces the whole back stack**, so Back never returns to sign-in.
- **Sign in:** email (trimmed, `something@something.tld`, ≤ 254) and password (only required: strength rules belong
  to sign-up, and checking them at sign-in would lock out older accounts). Field errors appear after the first
  Continue, then follow the input. A rejected pair is one message, "Wrong email or password", never saying which is
  wrong (`auth.credentials.invalid`).
- **Code:** 6 digits, checked as soon as the last one is typed. Errors stay under the field: `auth.otp.invalid`,
  `auth.otp.expired` (Resend fixes it), `auth.otp.too_many_attempts` (the challenge is locked; the only way on is Back
  to sign in for a new challenge). A rejected code is not sent again until it is edited. A new code can be requested
  after a 30 s countdown. Anything else is the usual overlay dialog (ADR-009 Amendment 1); a challenge that is gone
  (`common.resource.not_found`, e.g. after a restart) is the Not found dialog back to sign-in.
- The password never enters `SignInUiState` (state is compared, logged and previewed); the ViewModel keeps it.

### Module and boundaries
- `feature/auth/{domain, data, presentation, ui}` like Split. `domain`: `AuthRepository` (`signIn`,
  `observeChallenge`, `verifyCode`, `resendCode`, `session: StateFlow<Session?>`, `demoAccount`), `CodeChallenge`,
  `AuthErrorCodes`.
- **Auth knows no other feature.** After sign-in the ViewModel calls `PostSignInNavigation.openHome()`
  (presentation, a `fun interface`); `app:graph` binds it to `navigator.replaceAll(listOf(SplitRoute.Groups))` and
  makes `AuthRoute.SignIn` the start route. When the shell exists (M3) only that binding changes (done: Home,
  [ADR-022](ADR-022-super-app-home-and-mini-app-registry.md)).
- `app:graph` now offers `plazaFeaturesModule` (everything but the `Navigator`) and `plazaModule` (that + the
  sign-in-first `Navigator`). Android and iOS-Compose use `plazaModule`. The SwiftUI app has no sign-in screens yet
  (deferred since 2026-12-18), so its assembler uses `plazaFeaturesModule` with its own Split-first `Navigator` until
  the SwiftUI catch-up adds them.

### Without a backend
- `InMemoryAuthRepository` (`data`, `internal`) plays the server: one demo account (`demo@plaza.dev` /
  `plaza-demo`), a random 6-digit code per challenge, 5 min lifetime, 30 s resend cooldown, lock after 5 wrong codes.
  Time and randomness are injected (`TimeSource`, `Random`) for tests.
- **The code is shown on screen** (`CodeChallenge.demoCode`) instead of being emailed, and the sign-in screen shows
  the demo account (`AuthRepository.demoAccount`) with a "Use demo account" button. A real backend returns `null`
  for both, and the hints disappear. This replaces ADR-001's "code printed to the server log" while there is no
  server.
- The session lives in memory: every launch starts signed out. Keeping it (secure storage) comes with persistence
  (M2) and the security stage.

### Design system
- `PlazaPasswordField` (masked, Show / Hide, no autocorrect) and `PlazaCodeField` (one box per digit over a single
  hidden text field, so paste and autofill work) join `core:designsystem` and the catalog. `PlazaTextField` gains
  `visualTransformation` and `trailing`. Fields carry autofill content types (email / username, password, SMS code).

### Server (M6)
- Unchanged from ADR-001 apart from the first step: `POST` email + password → challenge id; `POST` challenge id +
  code → access + refresh tokens. Brute-force limits (attempts, cooldown) are enforced by the server; the client only
  shows them. `auth.credentials.invalid` (401) joins the ADR-009 catalog.

## Consequences
- Every launch shows sign-in until the session is stored (M2); the demo hints keep that one tap away.
- The fake's rules are the server's spec for M6: the same codes and limits, tested in `InMemoryAuthRepositoryTest`.
- SwiftUI catch-up: `AuthRoute` views (`SignInView`, `VerifyCodeView`), `PlazaPasswordField` / `PlazaCodeField`
  twins, `ViewModels` factories, then switch the SwiftUI assembler to `plazaModule`.
- Sign-out waits for Settings (M3); `session` is already there for it.

## Amendment 1 (2026-12-23): the phone's password manager
Options considered:
1. **System autofill through Compose** — chosen. Works with whichever manager the person uses, needs no dependency and no server.
2. Credential Manager (`androidx.credentials`), later with passkeys: one sheet for every way in, but saved passwords are shared
   with an app only when a website vouches for it (Digital Asset Links), and Plaza has no domain.
3. A password manager of our own as a mini-app: a product of its own, with much higher demands on security.

- The fields' content types are the whole contract: `Username` / `Password` at sign-in, `NewUsername` / `NewPassword` at sign-up,
  where the manager may suggest a strong password.
- Compose hands over what was typed when the last field is gone: after the code step, with the person signed in.
- It would do the same for a rejected password when the person goes back. `SavePasswordEffect` drops everything the server
  didn't accept (`canSavePassword`), and always the password typed to delete the account.
