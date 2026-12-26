# ADR-047: Accounts and transfers as modules, and money in a chat

- **Status:** Accepted
- **Date:** 2026-12-24
- **Amended by:** [ADR-050](ADR-050-marketplace.md): a payment to a person can be held until a purchase is over; no message in the
  chat tells of it
- **Amends:** [ADR-029](ADR-029-banking-ledger-cards-and-paging.md), [ADR-030](ADR-030-banking-payments-to-other-people.md) and
  [ADR-036](ADR-036-banking-on-the-server.md) (one `banking` module becomes three),
  [ADR-031](ADR-031-chat-outbox-and-simulated-people.md) (how a chat moves money),
  [ADR-027](ADR-027-one-app-database-and-split-on-room.md) (schema changes have migrations now)
- **Refines:** [ADR-004](ADR-004-module-map.md), [ADR-035](ADR-035-chat-between-accounts.md),
  [ADR-046](ADR-046-closing-an-account.md) (its error codes and routes)

## Context
Money in direct chats was hidden since chats became real. The old way led through Banking: Chat asked the app graph to open
Banking's send screen, and Banking told Chat what became of the payment. Banking itself held accounts, cards, every kind of
transfer and the main screen, so whoever wanted to send money depended on a whole bank.

### Who owns what
1. **`accounts`, `transfers` and a thin `banking`** — chosen. Accounts and their cards are what everything else stands on;
   transfers move money between them; Banking is the one screen that shows both. Dependencies go one way.
2. Transfers split from Banking, accounts staying there: Transfers needs accounts and Banking needs transfers, so they depend on
   each other.
3. Cards as a fourth module: a card can't exist without its account and closes with it, so the two would change together.

### What a message about money holds
1. **Only the transfer's id** — chosen. Amount and status have one owner, so a chat can't show something else than the bank does.
2. A copy of amount and status: every answer to a request has to reach the message too, and one lost update makes it lie.

### Who writes the message
1. **The server, from an event stored in the transaction of the transfer** — chosen. No transfer without its message, no message
   about money that never moved.
2. The app, after the payment: it may be killed between the two.

## Decision
```
banking ──► transfers ──► accounts
   └───────────────────────►┘
chat ──► transfers:api
```
- **`accounts`**: accounts, cards, the ledger and its paged history, with their screens. Knows neither of the other two: what
  opens from its screens and isn't its own goes through `OpenTransfers` and `OpenBank`, implemented by `app:graph`.
- **`transfers`**: between my accounts, payments to other people, requests for money, recipients, codes. `transfers:api` has
  `TransfersRoute` (any feature may open its screens and sheets), `TransferCards` (money between people as a chat shows it) and
  `CompletedPaymentHandler`.
- **`banking`**: only `presentation` and `ui` of the main screen. **It may use the `presentation` and `ui` of Accounts**: a card
  and a line of the ledger look the same in both. No other feature may do that.
- **Routes in `api`**: `AccountsRoute` and `TransfersRoute` live there, not in `presentation`, because other features open them.
- **Server**: `server/accounts` (`/v1/accounts`) and `server/transfers` (`/v1/transfers`) replace `server/banking`. Only
  `server/accounts` touches the ledger's tables; Transfers moves money through `Ledger` (`server/common`), in its own transaction.
  Each has its own version for `changes` and its own signal.

### Money between people
- **To a person, by id.** The server finds their account in the currency and never tells its number. No conversion: without such an
  account the payment is refused, and the app says so before sending (`GET /v1/transfers/people/{id}` lists only currencies). Any
  currency an account can have works: UAH, EUR, USD.
- **A request** is paid, declined by the payer or cancelled by its author. The first answer wins, under the lock of both people;
  a later one gets `transfers.request_closed`. A payment that answers a request names it, and must be exactly what was asked.
- **The event** (`transfers_event`) is written with the transfer and removed once Chat has its message; a crash in between repeats it,
  and the message is written once. It can't be edited or deleted.
- **In the app**, the conversation joins its messages with `TransferCards`. A message whose transfer isn't here yet says "Money". The
  sheet (`TransfersRoute.WithPerson`, `PayRequest`) belongs to Transfers and opens over the chat.
- **Offline** nothing is sent and nothing waits: money that leaves later than its owner thinks is worse than an error. Cards already
  here stay readable.
- **Groups have no money**: it wouldn't be clear who pays.
- **The demo** has a card of each kind, and its people pay what they are asked for after a few seconds.

### The app's database
- Version 2, with the first migration. Bank and chat tables only repeat the server, so they are made anew and the next sync fills
  them; Split and Budget exist on the device alone, and aren't touched. An unsent message in the outbox is lost.
- From now on every schema change is a new version with a migration and a test of it.

## Consequences
- An app from before this ADR can't talk to the new server: `/v1/banking` is gone. There is no release yet.
- Split still pays through the app graph (`SplitTransfersBridge`); it may use `transfers:api` directly later.
- iOS-Compose gets the screens through shared code. The native SwiftUI app caught up on 2026-12-25, with a sheet of its own
  (`PersonTransferView`).
