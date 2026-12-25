# ADR-044: Country of residence

- **Status:** Accepted
- **Date:** 2026-12-23
- **Amended by:** [ADR-048](ADR-048-the-profile-apart-from-sign-in.md): the profile has its own feature and contract
- **Amends:** [ADR-040](ADR-040-intro-sign-up-and-demo.md) (what sign-up asks for),
  [ADR-037](ADR-037-identity-check-and-first-account.md) (the country in the application),
  [ADR-025](ADR-025-settings-and-typed-datastore.md) (the default currency)
- **Refines:** [ADR-033](ADR-033-accounts-and-sessions.md) (the profile)

## Context
Sign-up didn't ask where somebody lives. The app offered euros to everyone, took any 8 to 15 digits for a phone number, and
the identity check had a free text field for the country. A profile couldn't be changed at all.

### Which countries
1. **Ukraine and the 21 countries of the euro area** — chosen. The bank has their money.
2. Every country — most would get a bank without their currency.

### What the country does to the currency
1. **It is a starting value** — chosen: the default currency in Settings and the first account's currency. A choice by hand
   wins, also after a move.
2. It decides the currency — simpler, but people are paid in other money than their country's.

### What can be changed, and when
1. **The phone always; names, birth date and country until the identity check is sent** — chosen. What the bank has checked
   can't be rewritten.
2. Everything always — the profile and the checked application would differ.

### Accounts from before
1. **They get a default, Ukraine** — chosen. Nothing in the app has to deal with "no country".
2. Ask at the next start — true data, and a screen for test accounts only.

### Phone formats
1. **An own table** — chosen: dial code, number of digits and grouping for 22 countries, tested in `shared/kernel`.
2. libphonenumber — every country and exact mobile ranges, but its multiplatform port is young and not fully compatible with
   the original, and the server and both apps would carry it.

## Decision
### Shared
`Country` and `PhoneNumber` live in `shared/kernel`, so the app and the server have the same rules. A number is stored as
`+` and digits. One of a country in the table must have that country's length; one of any other country is only checked for
8 to 15 digits. People keep their number when they move, so the phone needn't belong to the country of residence.

### API
| Request | Answer |
|---|---|
| `POST /v1/auth/sign-up` | needs `country`, ISO 3166-1 alpha-2 |
| `GET /v1/profile` | adds the personal data, `country` and `editable`, the fields that can be changed now |
| `PATCH /v1/profile` | changes the fields that are sent, all or none; answers with the profile |

- A locked field that differs is a field error, `auth.profile.field_locked`. The value that is already there is no change.
- What an old account never said can be added also after the check: nobody has checked it.
- The email isn't changed here: it is the second factor, so a change needs a code.
- The name others see follows the first and last name.

### Identity check
The application shows the profile's country, whatever a draft says, and takes a copy when it is sent. From then on the copy
is the bank's. A rejected application unlocks the profile again. `server:kyc` tells `server:auth` through `IdentityChecks`
in `server:common`; the features still don't know each other.

### App
- The country stands before the phone. Choosing one fills in its dial code, unless a number has been begun.
- The session file keeps the country (field 7), so the default currency works offline. `ResidenceSource` in `feature:auth:api`
  gives it to other features. The rest of the profile is only in memory.
- `ProfileRepository` reads and changes the profile. The account page uses it (ADR-045).
- The demo lives in Ukraine and has passed the check, so only its phone number changes.

## Consequences
- An app from before this can't sign up on a new server, and a new app needs a new server. Both are released together for now.
- Sign-ups that wait for their code during the update have to start again.
- Someone who never chose a default currency and lives in Ukraine now sees hryvnias instead of euros.
- Lengths and groups are of common mobile numbers; an unusual but real number of one of the 22 countries could be refused.
- A new country needs a line in `Country`, and its name in both languages in `core/designsystem`.
- SwiftUI gets the country, the phone field and the profile with its catch-up.
