# ADR-029: Banking mini-app: a ledger on Room, cards, paged history

- **Status:** Accepted (amended: the paged history in SwiftUI, see "Amendment 1")
- **Date:** 2026-12-20; search in the history added 2026-12-21
- **Refines:** [ADR-004](ADR-004-module-map.md) (`feature:banking:api`, a fourth feature `database` module),
  [ADR-022](ADR-022-super-app-home-and-mini-app-registry.md) (a fourth mini-app),
  [ADR-026](ADR-026-budget-and-room-database.md) (Budget imports from a second source),
  [ADR-027](ADR-027-one-app-database-and-split-on-room.md) (more tables in `plaza.db`)
- **Amended by:** [ADR-036](ADR-036-banking-on-the-server.md): the server keeps the ledger and its
  rates, the app a copy; no demo accounts; [ADR-041](ADR-041-banking-is-the-main-screen.md) Amendment 3: accounts
  before cards on the main screen, and a history of one card;
  [ADR-047](ADR-047-accounts-transfers-and-money-in-chat.md): accounts, cards and history are the module `accounts`;
  [ADR-054](ADR-054-bank-payments-in-split.md): a card payment opens a sheet and can be split with a group

## Context
The fourth mini-app is a bank: accounts in different currencies, payment cards, a long transaction history and
transfers between my own accounts. Money is simulated, as everywhere in Plaza, but the model should be one a real
bank client would accept: a balance that can't drift from its history, a transfer that can't be applied twice, a
history that doesn't load a year of rows at once. Card spending also belongs in the budget, so Budget gets a second
import source next to Split.

### Balances
1. **A ledger: the balance is the sum of the account's postings** — chosen. A transfer writes one transfer row and
   two postings (debit, credit) in one transaction; nothing stores a balance that could disagree with the history.
2. A stored balance column updated with each posting — one query cheaper, but two writes that must stay in step.

### Transfers
1. **Idempotency key per transfer screen (`TransferKey`, a UUID), the transfer row's primary key** — chosen. A second
   send with the same key and the same request is a no-op; with a different request it fails with
   `IDEMPOTENCY_CONFLICT`. The check, the balance check and the writes run in one `IMMEDIATE` transaction
   (`DatabaseTransactions.write`), so two sends can't both pass the balance check. In the app a conflict means that an
   earlier try was made and only its answer was lost: the sheet closes and the account's history shows that transfer.
   The key is never renewed, or the money could move twice.
2. Disable the button only — a double tap, a retry after a lost answer, or two screens would still send twice.

Between currencies the transfer is converted at today's rate from `feature:rates:api` (half-even rounding); the
screen shows the quote and sends exactly the quoted amounts, and the transfer row stores the rate it used.
The balance can't go negative (`INSUFFICIENT_FUNDS`); same account, an amount below one minor unit after converting
and a currency other than the account's are errors too (`BankingErrorCodes`).

### History
1. **Paging 3 (`androidx.paging` 3.5.3, KMP) over a keyset query** — chosen. The domain pages by a
   `TransactionCursor(occurredAt, id)` (no paging types in the domain); `TransactionsPagingSource` in presentation
   adapts it; day headers come from `insertSeparators`; a new posting or a filter change invalidates the source.
   Keyset instead of `OFFSET`: a page doesn't shift when a transfer lands while scrolling, and the query uses the
   `(account_id, occurred_at, id)` index.
2. Room's own `PagingSource` (`room-paging`) — ties the domain to Room's paging and offset-based keys.
3. Load everything into a `LazyColumn` — fine for 50 rows, not for a bank's history.

`paging-compose` brings `androidx.compose.runtime` 1.9.0 on iOS; iOS-Compose isn't built while iOS builds are paused
(2026-12-18), so that combination is unverified until then. Versions checked 2026-12-20.

### Search in the history (2026-12-21)
Where:
1. **Inside one account's history** — chosen. The app bar's title turns into a search field; the list, its paging and
   its rows stay the same, only the query gets narrower.
2. A separate screen over all accounts — finds a payment without knowing its account, but needs its own screen, a
   query across currencies and the account's name in every row. Can still be added on top of the same query.

How text is matched. SQLite's `LIKE` ignores the case of ASCII letters only: "тарас" doesn't find "Тарас", "cafe"
doesn't find "Café".
1. **A `search_text` column folded in Kotlin** (`SearchText`: lower case, no accents, one kind of apostrophe) — chosen.
   It holds the title and the payment's purpose; the typed text is folded the same way and looked up with `instr`, so
   any part of a word matches and `%` or `_` mean nothing special. It reads every line of the account, which is
   nothing for thousands of them.
2. FTS4 — a real index, but it matches from the start of a word only and needs a second table kept in step.
3. FTS5 — not in Android's own SQLite as far as we know; it would mean shipping SQLite in the APK.

Amounts are a range, "from" and "to", not text: people remember roughly what they paid, not the exact sum. Either end
may be open, both are included, and the sign doesn't matter (the money in / out filter is for that).

### Card details
1. **Masked number, a "Show" button, auto-hide after 30 seconds** — chosen for v1. No biometric prompt and no
   `FLAG_SECURE` yet: both are platform work listed under Security in the roadmap.
2. Biometric prompt before showing — needs a platform abstraction for Android and iOS; later.

### Budget import
1. **`feature:banking:api` exposes `CardPaymentsSource`; Budget's `ImportCardPayments` reads it** — chosen, the same
   shape as Split → Budget (ADR-026). Banking knows nothing of Budget.
2. Banking writes into Budget — Banking would depend on Budget.

## Decision
- **Modules** `feature/banking/{api,domain,data,database,presentation,ui}`; mini-app id `banking`, tile order 40.
  Screens: overview (cards carousel, accounts with balances), card details (flip to show number, expiry and CVV;
  freeze / unfreeze), account history (paged, filter all / incoming / outgoing), transfer sheet.
- **Storage** (in `plaza.db`, still version 1): `banking_account` (currency per account), `banking_card`,
  `banking_transaction` (signed minor units, kind, epoch millis), `banking_transfer` (idempotency key, both amounts,
  the rate as unscaled + scale). Money is minor units with the account's currency.
- **Demo data**: on first open, 120 days of history from a fixed seed (salary, interest, bills, card payments in UAH
  and EUR), three accounts and two cards with Luhn-valid demo numbers. `banking_demo_seed` records it, so the seed
  runs once, inside the same transaction as its rows.
- **Search**: `TransactionQuery` (money in / out, text, `DayRange`, `AmountRange`) replaces the bare filter in
  `transactionsPage`; every condition has to hold. Typed text waits 300 ms for a pause, the rest applies at once.
  Closing the search clears text, period and amount and keeps the money in / out filter. The "Amount" sheet and the
  date picker belong to the screen and aren't `ModalRoute`s (ADR-018): they edit its own filter and return nothing.
- **Budget**: "From a card" imports card payments of the last 30 days, each into the preset category of the merchant
  (`CardPayment.categoryKey`, falling back to Other), dated the day it was paid, converted at today's rate when in
  another currency. `budget_expense.bank_transaction_id` with a unique index makes a second import a no-op, like
  Split's `(groupId, expenseId)`.

## Consequences
- The demo card number and CVV are stored in the app database in clear text. Fine for demo values; a real card would
  never be stored on the device (a token from the issuer instead).
- Balances are a `SUM` per account on every change; with thousands of rows per account this would want a cached
  balance updated in the same transaction.
- The rate used by a Budget import isn't stored with the expense (as in ADR-026).
- `search_text` repeats the title and the purpose: whoever writes a ledger line fills it through `SearchText.of`, and a
  change of the folding rules needs the stored column folded again.
- iOS-SwiftUI got Banking in the SwiftUI catch-up (Amendment 1); the iOS-Compose app shows it through the shared UI (not run
  while iOS builds are paused).

## Amendment 1 (2026-12-24): the paged history in SwiftUI
Compose reads `Flow<PagingData<…>>` with `paging-compose`; SwiftUI has nothing like it, and Paging's own presenter is not
made to be used from Swift.
- **`core:paging` with `PagedItems`** wraps Paging's `PagingDataPresenter`: one flow with the loaded items and one status
  (loading, failed, empty, loading more, …). Swift says which row came up and calls retry. The ViewModel stays the same for
  all clients, and the class is common code, so its tests run on the JVM.
- **Rejected:** a second, simpler paging for iOS in the ViewModel. It would have to repeat what Paging does: cached pages,
  invalidation after a payment, retry.
- iOS habits where they differ from Android: the days are sections of the list, the search is `.searchable`, "Close account" is in
  the "More" menu, a period has a date picker for each end (iOS has none for a range), and freezing a card shows no message,
  because the switch already says it.
