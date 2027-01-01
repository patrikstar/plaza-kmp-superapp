# ADR-036: Banking on the server

- **Status:** Accepted
- **Date:** 2026-12-22
- **Refines:** [ADR-029](ADR-029-banking-ledger-cards-and-paging.md) (the same ledger, kept by the server),
  [ADR-030](ADR-030-banking-payments-to-other-people.md) (payments reach real people, codes come by email),
  [ADR-032](ADR-032-server-foundation.md) (a third feature module, `server/banking`),
  [ADR-035](ADR-035-chat-between-accounts.md) (its live connection carries signals of other features)
- **Amended by:** [ADR-037](ADR-037-identity-check-and-first-account.md) (the first account comes from the identity check),
  [ADR-038](ADR-038-bank-products-on-one-ledger.md) (accounts have a kind);
  [ADR-047](ADR-047-accounts-transfers-and-money-in-chat.md): `server/accounts` and `server/transfers` instead of `server/banking`;
  [ADR-056](ADR-056-tickets.md): card payments the user makes, and their refunds

## Context
Banking lives on one phone: demo accounts, a simulated recipient's bank, and money that disappears with a sign-out. Now
that people have accounts, their money should exist once, on the server, and one person should be able to pay another.

### Who calculates the money
1. The app writes offline, the server merges later, as in Chat: two phones could spend the same money, and somebody would
   have to be told afterwards that their payment didn't happen.
2. **The server** — chosen. Moving money needs the network. The history and balances stay readable without it.

### Where the first money comes from
1. The demo accounts and their 120 days of history for everybody: made-up records on the server, which we don't want.
2. **An empty bank with "Open account"; the first account gets a welcome bonus** — chosen. The bonus is an ordinary ledger
   line, so the balance is still the sum of the lines. Only the first account: otherwise opening more would print money.

### How the phone learns what changed
1. The whole history every time: simple, and slower with every payment.
2. **A version per person, one higher with every changed ledger line** — chosen, the idea of ADR-035. The app asks for the
   lines after the version it has. Accounts, cards and recipients are few, so they always come complete.

### Two changes at once
1. Optimistic: calculate, write, start over on a conflict.
2. **Lock the person's `banking_customer` row first** — chosen. Everything about one person's money happens in a row, so the
   balance check can't be outrun and versions have no gaps. A payment between two people locks both, always in the same
   order: otherwise two who pay each other at the same moment would wait for one another forever.

## Decision
- **API** (`feature/banking/contract`, `/v1/banking`): `changes?after=`, `rate`, and `PUT` for accounts, transfers, payments
  and a card's freeze. The app makes the ids, so a request can be repeated after a lost answer; the same id with other
  details is an idempotency conflict. `banking_changed` in the live connection tells every device of the person to ask.
- **Accounts**: UAH, EUR or USD, one in each (ADR-038), with any number of virtual cards (ADR-041 Amendment 4). Bonus: 50 000 UAH, 1 000 EUR or 1 000 USD. IBANs are
  Ukrainian with a bank code that no real bank has (`999999`), card numbers start with `400099` or `555599`.
- **Payments inside Plaza**, to an IBAN or card of this bank, arrive at once. Currencies must match: no conversion on the way
  to somebody else. A number of this bank that nobody has is refused before money moves.
- **Payments to other banks** are simulated by the server: pending, then answered after three seconds by a loop that reads what
  is due from the database, so a restart loses nothing. As in payment sandboxes the number decides: one that ends with
  `0000` is a closed account, and the money comes back as a refund.
- **Large payments** (ADR-030's limits) need a code, sent by email like the sign-in code and stored as a hash. It fits one
  payment only: its id, account, amount and recipient. 5 minutes, 3 tries, 10 codes in 10 minutes.
- **Exchange rates**: the server asks Frankfurter itself and keeps an answer for an hour (`PLAZA_RATES_URL`). The transfer names
  the rate the user saw; if it is another one by now, nothing moves and the app shows the new amount.
- **Shared with the apps**: `Iban` and `CardNumber` moved to `shared:kernel`, so both sides refuse the same typos. A Ukrainian
  account now takes EUR and USD too, as real ones do: Plaza's own are such accounts.
- **Shared by server features**: emails, hashing of secrets and `LiveConnections` moved to `server/common`.

### In the app
- **Room keeps a copy** that only `BankingSync` writes, never a screen: nothing of ours can be there that the server
  doesn't know, so there is nothing to merge. A write goes to the server, then the copy is refreshed before the screen
  goes on. The balance is the server's number, not the sum of the lines here: some may still be on their way.
- **`banking_sync`** holds the version the copy has. An answer is applied only if the version is still the one it was
  asked with; otherwise it is thrown away and the question asked again. So a signal, a screen and a write can refresh at
  the same time without a lock. No row means "never loaded", which a screen shows as an error with Retry, not as an
  empty bank.
- **One live connection** (`LiveConnection` in `core:network`) for every feature: the first one who listens opens it. The
  server's first frame is the sign to ask for what was missed. Each feature reconnects by itself, with a growing pause.
- **Gone**: demo accounts and their history, `SimulatedRecipientBank`, codes shown on the screen, `IncomingPayments` (nobody
  simulates people who pay any more), Banking's use of `rates:api` (a transfer uses the bank's rate).
- Payments another mini-app asked for are still told to it when they complete (ADR-030). After a new sign-in the history
  comes back and they are told again; its handler ignores what it knows.

## Consequences
- No card purchases happen on the server, so Budget has nothing to import from cards.
- The app needs a connection to open an account, move money or freeze a card. Without one it says so and changes nothing.
- Card numbers and CVVs are in the database in clear text. Fine for made-up ones; a real bank keeps tokens.
- Balances are summed on every request; an index covers it. Years of history would want a stored balance next to the lines.
- Deleting an account deletes its money. What was sent to others stays theirs.
- Split's debts and money in chats can use this once they sync; `reference` is there for it.
