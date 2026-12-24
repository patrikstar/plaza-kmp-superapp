# ADR-042: Inactivity, and an app lock with a PIN and biometrics

- **Status:** Accepted (Amendment 1: iOS)
- **Date:** 2026-12-23
- **Refines:** [ADR-028](ADR-028-session-on-the-device.md) and [ADR-034](ADR-034-app-session-with-the-server.md) (what stands
  between a stored session and the screen), [ADR-021](ADR-021-sign-in-email-password-otp.md) and
  [ADR-041](ADR-041-banking-is-the-main-screen.md) (what opens after sign-in),
  [ADR-025](ADR-025-settings-and-typed-datastore.md) (Settings), [ADR-017](ADR-017-screen-template-and-ui-patterns.md) (sheets
  and dialogs)

## Context
A session stays on the phone for 30 days without use, and a cold start opens Banking without any check. Whoever holds the
unlocked phone sees the money. Wanted: biometric entry, and a reaction to 10 minutes without actions.

### What happens after 10 minutes
1. **A dialog, "Are you still here?", then the lock; without a PIN, the end of the session** — chosen. Someone who is only
   reading answers with one tap, and nobody's app stays open for good.
2. The lock at once — interrupts someone who is still there.
3. Nothing for those without a PIN — their app would stay open.

### What a logout by inactivity does with the data
1. **The session ends the way the server ends it (ADR-034): the data stays for the same person** — chosen.
2. Settings' "Sign out" — erases the data, and Split and Budget have no copy on the server yet. Ten idle minutes must not
   cost anybody their expenses.

### When the app locks
1. **On a cold start and after an unanswered dialog, time in the background included** — chosen.
2. Also on every return from the background — tiresome, e.g. when fetching a code from the mail app.
3. Only after 10 minutes — restarting the app would get around it.

### Without biometrics
1. **Plaza's own PIN** — chosen. Works on every phone, offline; knowing the phone's PIN is not enough.
2. The phone's PIN or pattern — no screens to build, but whoever knows it gets into Plaza too.
3. The full sign-in — needs the server and the mailbox every time.

### Who has it
1. **Offered after sign-in, off by default** — chosen. Without it inactivity ends the session.
2. Always on.

## Decision
### PIN
- 4 digits, entered twice when it is set. No PIN, no lock: biometrics are only a faster way past the same lock.
- It is kept in its own file, encrypted with a key from the device's key storage (`deviceFileCipher`, ADR-034), next to the
  number of failed attempts. No hash: 10,000 combinations make one useless once the file can be read.
- The check and the count are one write to the file, so killing the app doesn't give an attempt back. A correct PIN resets the count.
- After 5 wrong PINs, or by "Forgot PIN?", the session ends the way the server ends it (ADR-034): the data stays, the same
  person finds it after signing in, anybody else starts empty.
- The end of a session, for any reason, removes the PIN. The next sign-in offers a new one.

### Biometrics
- `androidx.biometric` 1.4.0, strong (class 3) only. The prompt opens by itself with the lock screen; "Use PIN" closes it.
- The result only opens the lock; no key is bound to it. The tokens must stay usable without a person, e.g. for a refresh.
- Offered after the PIN, and only when the phone has biometrics set up.

### Inactivity
- An action is a touch or typing, also in sheets and dialogs, which are windows of their own on Android.
- After 10 minutes the dialog opens and counts down 60 seconds. "Yes" starts the 10 minutes over. "Log out" ends the session.
  Only its buttons count: a tap outside or Back does nothing.
- No answer: with a PIN the app locks, without one the session ends.
- Time in the background counts. Back after more than 11 minutes there is nobody to ask: the lock or the intro opens at
  once, before the first frame, so the old screen doesn't flash. Between 10 and 11 the dialog shows the seconds left.
- Without a PIN the time of the last action is also stored, so an app the system closed in the background follows the same
  rule on its next start. With a PIN a cold start always locks.
- Time is measured by a clock that also runs while the phone sleeps and that nobody can set. It starts over when the phone
  restarts, so the stored action has the wall clock's time too, and the longer of the two times counts.
- Both times are constants, not settings.

### Lock screen
- While locked, the screens stay in the composition, but are not drawn, not read out and have no focus: leaving it would
  clear their ViewModels, and with them a half-written form. An opaque screen lies above them.
- A sheet or a dialog is a window of its own and would show above the lock. Each asks `LocalScreensGuard`
  (`core:designsystem`) and stays closed while locked. So features open them only through `PlazaModalSheet`,
  `PlazaDatePickerDialog` and the dialogs of `ScreenOverlays`; an architecture test checks it.
- Back leaves the app, which stays locked.
- A demo and the screens before sign-in have neither the dialog nor the lock.

### Where
- `feature/applock`, a platform feature (`domain`, `data`, `presentation`, `ui`). `AppLock` in `domain` makes every decision and
  needs only a clock, a repository and `ProtectedSession`, which the app graph implements with Auth.
- The shell knows no lock: `PlazaApp(gate = …)` wraps the screens, and the assemblers pass `AppLockGate`.
- `SessionAppStart` starts the lock before it reads the session, so the first frame is already locked.
- After sign-in the offer lies over what opened before (Banking, or the identity check for a new account).
- Settings has one row, "PIN and biometrics", for one's own account. Behind it: a switch for the lock, "Change PIN", a switch for
  biometrics. Turning the lock off and changing the PIN ask for the current one, turning biometrics on asks for them.

## Consequences
- **Without a PIN, every return after 11 minutes is a full sign-in:** password, a code by email, and a running server. The
  offer after sign-in says so.
- Forgetting the password as well as the PIN takes a password reset ([ADR-043](ADR-043-password-reset.md)); the data stays then, too.
- The lock guards the screen, not the files: those are guarded by their encryption.
- Someone already signed in when this ships gets no offer, only the switch in Settings.
- A fingerprint added to the phone later opens Plaza too.
- The recents screen still shows the last picture of the app; screenshot protection is a separate step.
- A lock file that can't be read counts as no PIN, as for every DataStore file here.
- iOS-Compose gets the PIN through shared code. Face ID, Touch ID and SwiftUI: Amendment 1.

## Amendment 1 (2026-12-24): iOS
- **Biometrics are Face ID or Touch ID through `LocalAuthentication`, in both apps**, with the policy "biometrics only": the device's
  passcode doesn't open Plaza, as on Android. `NSFaceIDUsageDescription` is in both apps; without it iOS ends an app that asks for Face ID.
  Someone who refuses Face ID to Plaza keeps the PIN, and the switch is gone until they allow it in the iOS settings.
- **In SwiftUI the lock is a window of its own above the app's** (`AppLockWindow`). **Rejected:** a view over the screens: sheets
  and alerts would lie above it, and closing them on every lock, as `LocalScreensGuard` does it in Compose, would lose what was typed
  in them. Here everything under the lock stays as it is, hidden from VoiceOver.
- "Are you still here?" is drawn in that window too, not a system alert: its seconds change.
- The return of the app is taken from `willEnterForeground`, not from `scenePhase`, which changes only after the first frame.
- The question and the lock answer to `LockViewModel`, the same as in Compose; `UserActivity` only reports touches, typing and the app going away.
- iOS keeps a picture of the app for the app switcher and shows it for a moment on return. Covering it belongs to the
  screenshot protection, as on Android.
