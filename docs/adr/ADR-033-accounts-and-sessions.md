# ADR-033: Accounts, sign-in and sessions on the server

- **Status:** Accepted (sign-up also asks for the person's name, birth date and phone since [ADR-040](ADR-040-intro-sign-up-and-demo.md);
  password reset, with a limit of its own: [ADR-043](ADR-043-password-reset.md);
  the profile has a country and can be changed: [ADR-044](ADR-044-country-of-residence.md))
- **Date:** 2026-12-22
- **Amended by:** [ADR-048](ADR-048-the-profile-apart-from-sign-in.md): `/v1/profile` belongs to `feature/profile/contract`
- **Refines:** [ADR-021](ADR-021-sign-in-email-password-otp.md) (the server side of its flow),
  [ADR-032](ADR-032-server-foundation.md) (the first feature module)
- **Amends:** [ADR-009](ADR-009-error-handling.md) (`common.request.malformed`)

## Context
ADR-021 fixed the sign-in flow and let a fake in the app play the server. Now the server takes over, and adds what a
fake didn't need: registration, tokens, deleting an account. The server is the source of truth for a user's data: the
app's copy is wiped at sign-out and loaded again at the next sign-in.

### How a request proves who sent it
1. **A short-lived JWT plus a rotating refresh token** — chosen (ADR-001). Requests are checked without the database;
   the refresh token is where a session can be ended.
2. One opaque token looked up on every request — simpler and revocable at once, but shows less of what mobile backends
   do.

### Ending a session
1. **No sign-out endpoint** — chosen. The app may be offline or never call it, so the server can't rely on it: the
   session expires by itself. The app forgets its tokens.
2. `POST /v1/auth/sign-out` — closes the session at once, when it arrives.

## Decision
### API
`feature/auth/contract` holds the routes, requests, responses and error codes; `shared/contract` the error format.

| Request | Answer |
|---|---|
| `POST /v1/auth/sign-up`, `/sign-in` | a challenge; the code goes out by email |
| `POST /v1/auth/challenges/{id}/verify` | the profile and tokens |
| `POST /v1/auth/challenges/{id}/resend` | the challenge with a new code |
| `POST /v1/auth/refresh` | the next pair of tokens |
| `GET /v1/profile` | id, name, email |
| `POST /v1/profile/delete` | 204; needs the password again |

### Rules (`AuthRules`; what a sign-up may contain: `SignUpRules` in the contract)
- **Codes** keep ADR-021's rules: 6 digits, 5 minutes, a new one after 30 s, locked after 5 wrong ones. The row is
  locked while a code is checked, so guesses sent at once are all counted.
- **An account appears with the right code**, not before: until then its data waits in the challenge.
- **Nobody learns who has an account.** Wrong password and unknown email look the same and take equally long. Signing up
  with a taken email answers as usual, and its owner gets an email saying so.
- **Access tokens** live 15 minutes, **sessions** 30 days since their last refresh. A refresh token works once. Using an
  old one means two parties have it, so the session ends for both; for 30 s it is allowed, because the answer may have
  been lost on the way.
- **Limits:** 10 attempts per email in 15 minutes, 60 auth requests a minute per address.

### Secrets
- Passwords and codes are stored as Argon2id hashes (19 MiB, 2 passes: OWASP's minimum), refresh tokens as SHA-256,
  which is enough for 256 random bits.
- The key that signs access tokens is `PLAZA_TOKEN_SECRET`. Without it the server makes one up at every start, so there
  is no default key to leave in a deployment; the apps then only refresh once.
- Requests and responses with a secret have no generated `toString()`.
- No demo account (removed with [ADR-035](ADR-035-chat-between-accounts.md)): registering works with any address locally.

### Error codes in two places
ADR-004 keeps `contract` away from presentation, and presentation maps codes to texts. So `AuthErrorCodes` stays in the
app's domain, and `AuthApiErrorCodes` is what travels. The values are the same.

Versions (latest stable, checked 2026-12-22): Password4j 1.8.4, Angus Mail 2.0.5; the rest is Ktor and Exposed.

## Consequences
- An access token of a deleted account is still accepted for up to 15 minutes. `GET /v1/profile` notices; a feature that
  writes must fail on the missing user (a foreign key does it).
- Ten wrong passwords keep the owner of an email out for 15 minutes too. Accepted: the alternative is unlimited guessing.
- The limit per address sees the proxy's address once the server runs behind one; deployment must configure that.
- Emails are English only: the server doesn't know the app's language yet.
- `params` of Problem Details (ADR-009) come with the first error that has any.
- The app's side is [ADR-034](ADR-034-app-session-with-the-server.md).
