# ADR-046: Closing an account

- **Status:** Accepted
- **Date:** 2026-12-23
- **Amended by:** [ADR-047](ADR-047-accounts-transfers-and-money-in-chat.md): the routes and error codes are now `/v1/accounts/{id}/closed` and
  `accounts.*`
- **Refines:** [ADR-038](ADR-038-bank-products-on-one-ledger.md) (one account per currency),
  [ADR-041](ADR-041-banking-is-the-main-screen.md) (what the main screen shows)

## Context
An account could be opened in every currency, but never closed.

### Its history
1. **Stays, under "Closed accounts"** — chosen. A bank keeps it, and other accounts' transfers still make sense.
2. Goes away with the account — a simpler app, but the user loses the record of their own money.

### The last account
1. **Can be closed** — chosen. The identity is still confirmed (ADR-037), so a new account opens without another check.
2. Can't: the main screen would never be empty again, but the user would be kept against their will.

## Decision
- `PUT /v1/banking/accounts/{id}/closed` → 204. It can be sent again. There is no way back.
- **Only an empty account** (`banking.account.not_empty`) **without a payment on its way** (`banking.account.payment_pending`):
  another bank may still return that money, and a closed account must not get any. Both are checked under the customer's lock,
  like every write of the bank, and so is that an account is open before anything moves to or from it.
- **Its cards close with it.** The app no longer shows them; the rows stay, because the history says which card paid.
- **To everybody else the account is gone:** its IBAN and card numbers are "no such recipient". They are never given out again, so
  money sent to an old number can't reach a stranger.
- **Its currency is free** for a new account, with another number. The welcome bonus is only for the first account ever opened.
- The row stays, with `closed_at`; `changes` still lists it with `closedAt`.

### App
- The account's history has "Close account", which asks first, or says what is in the way. After closing, the main screen
  opens, not the previous one: that may be a card that has just closed. The slider shows the account before the closed one, or
  else the next one.
- "Closed accounts" is at the end of the main screen, only when there are any. A closed account opens its history, without
  transfers.

## Consequences
- The app's database has a new column. Before the release there are no migrations (ADR-027): the app's data has to be cleared.
- An app from before this ADR would show a closed account as an open, empty one.
- Closing only a card is a separate, later step.
- iOS-Compose gets the screens through shared code, not built yet; SwiftUI: its catch-up.
