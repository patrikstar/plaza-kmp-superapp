# ADR-037: Identity check (KYC) and the first account

- **Status:** Accepted (it opens after a sign-up and starts with its data since [ADR-040](ADR-040-intro-sign-up-and-demo.md);
  its country is the profile's: [ADR-044](ADR-044-country-of-residence.md))
- **Date:** 2026-12-22
- **Refines:** [ADR-032](ADR-032-server-foundation.md) (a fourth feature module, `server/kyc`),
  [ADR-036](ADR-036-banking-on-the-server.md) (how a person gets the first account)

## Context
Anybody can open an account with one button. A bank first has to know who the person is. The identity check becomes a
mini-app of its own, and its result is the first account, in the currency the person chose. Money and documents are
made up, so the check is simulated, but its states and rules should be the ones a real one has.

### Who owns it
1. Part of Banking: fewer modules, but the bank would keep documents, and nobody else could ask whether a person is known.
2. **A feature of its own** — chosen. It answers "who is this", Banking keeps money. They know each other through interfaces in
   `server/common` only, like `UserDirectory`.

### What is checked
1. A form only.
2. **A form, then photos of the document and a selfie** — chosen, in two steps: the photos come after the form works.

### Who answers
1. An employee in an admin panel: a second client to build before the first person gets an account.
2. **The server, after a few seconds** — chosen. The states are the same, so an employee can take over later.

### Where an unfinished form waits
1. On the phone: no request per step, but personal data lies there, and is gone after a sign-out.
2. **On the server** — chosen. It can be continued on another phone.

## Decision
- **API** (`feature/kyc/contract`, `/v1/kyc/application`): `GET`, `PUT draft`, `POST submit`. One application per person. `kyc_changed`
  in the live connection tells the apps to ask again.
- **States**: draft → in review → approved or rejected; saving a draft reopens a rejected one. An application that is in review or
  approved can't be edited.
- **A draft may be unfinished or wrong**; everything is checked when it is sent: 18 years, a valid document, the formats of
  numbers, names in Latin letters. The check digit of the tax number isn't verified, so that a made-up one can be typed.
- **The answer** comes after three seconds from a loop that reads what is due from the database, so a restart loses nothing. As with
  payments (ADR-036) the number decides: a document that ends with `0000` isn't confirmed.
- **The first account** is opened through `FirstAccount`, which Banking implements, before the approval is saved. Its id is the
  application's id. If the server stops in between, the next try finds the account and only saves the answer. Somebody who has
  an account gets no other.
- **Personal data**: a rejection erases the tax and the document number, an approval leaves their last four digits. Deleting the
  account deletes the application. Contract classes with personal data are plain classes, so they can't get into a log.

- **Banking opens accounts only for people it knows**: it asks `VerifiedIdentities` (`server/common`), which KYC implements, and
  takes the card holder's name from there. Otherwise 403 `banking.account.identity_required`.
- **App**: a mini-app of its own (`feature/kyc`). The form has six steps (ADR-039 added the photos) and saves the draft after each; it opens at the first
  one that isn't finished. The application is kept in memory only, no personal data in the database or the saved
  instance state. Banking sees the status through `feature:kyc:api` and opens the check through `OpenIdentityCheck`.

## Consequences
- Whoever opened an account before this keeps it and can use it, but passes the check before opening another.
- The form needs the network at every step.
- A real bank has to keep the documents for years, encrypted. This one forgets them on purpose.
- Until an answer the numbers are in the database in clear text.
- One person can pass the check with several Plaza accounts: the numbers aren't kept, so they can't be compared.
