# ADR-043: Password reset

- **Status:** Accepted
- **Date:** 2026-12-23
- **Refines:** [ADR-033](ADR-033-accounts-and-sessions.md) (challenges, limits, sessions),
  [ADR-021](ADR-021-sign-in-email-password-otp.md) (the code step, saving passwords)

## Context
A forgotten password left no way into the account, and "Forgot PIN?" (ADR-042) leads to the full sign-in, which needs it. A
code by email was planned (ROADMAP). A link in the email needs a domain that opens the app, and Plaza has none.

### Steps
1. **Email, then the code, then the new password** — chosen. A wrong code is noticed before anybody thinks of a password, and
   the code screen exists. The server needs one more step: the right code gives a permission to set a password.
2. The code and the new password on one screen — one request less, but a wrong code is found out last.

### After the new password
1. **Signed in at once** — chosen. The code has just proved the mailbox; a second one would prove the same.
2. Back to sign-in — checks the new password, for the price of another code.

### Other devices
1. **All their sessions end** — chosen. Whoever stole the password is out.
2. They stay — convenient, also for the thief.

### Another check besides the code
1. **None** — chosen.
2. The date of birth — easy to find out, and accounts from before ADR-040 have none.

## Decision
### API
| Request | Answer |
|---|---|
| `POST /v1/auth/password-reset` | a challenge; the code goes out by email |
| `POST /v1/auth/password-reset/{id}/verify` | a reset token: the permission to set a password |
| `POST /v1/auth/password-reset/complete` | the profile and tokens, like a verified sign-in |

A new code is asked for as for any challenge, `POST /v1/auth/challenges/{id}/resend`.

### Rules
- **Codes** are ADR-033's: 6 digits, 5 minutes, locked after 5 wrong ones. A challenge remembers its purpose: a sign-in code
  gives no reset token, and a reset code doesn't sign in.
- **The reset token** works once and for 10 minutes. It is `<id>.<256 random bits>`, stored as SHA-256, like a refresh token. A
  password that is too short doesn't use it up. Used, late or made up is one answer, `auth.password_reset.expired`.
- **Nobody learns who has an account.** An unknown email gets the same answer; its owner gets an email that there is no account.
- **A new password ends what the old one started:** every session, sign-ins that wait for their code, other reset tokens. It
  also clears the count of wrong passwords.
- **Resets have a limit of their own,** 5 codes per email in an hour. Ten wrong passwords must not close the way out, and no
  password stands before this code, so guessing it is limited harder than at sign-in (at most 25 guesses an hour).

### App
- "Forgot password?" on the sign-in screen → `AuthRoute.ForgotPassword`, with the typed email → `VerifyCode` with
  `CodePurpose.PasswordReset` → `NewPassword`, which takes the code step's place: the code is used up, so Back leads to the email.
- The reset token stays in the data layer, in memory. After a restart, or after 10 minutes, the last screen offers to start again.
- The data on the phone follows ADR-034: the same person finds it, also after "Forgot PIN?". The PIN is offered anew.
- The last screen shows the email in a read-only field, so a password manager knows whose password to replace
  (ADR-021 Amendment 1).

## Consequences
- Whoever reads the mailbox gets into the account. That was half true already: the second factor is the same mailbox.
- Access tokens that are already out work for up to 15 minutes, as after a deletion (ADR-033). An open WebSocket (ADR-035) stays
  open until it breaks; it carries ids of conversations, not messages.
- Somebody can use up another person's 5 resets in an hour. Accepted, as for sign-in attempts.
- If the answer to the last step is lost on the way, the password is changed but the app doesn't know: it offers to start again,
  and signing in with the new password works too.
- Changing the password while signed in (Settings) is a separate, later step.
- iOS-Compose gets the screens through shared code, not built yet; SwiftUI has its own since 2026-12-24.
