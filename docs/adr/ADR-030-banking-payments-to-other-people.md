# ADR-030: Banking payments to other people

- **Status:** Accepted
- **Date:** 2026-12-20
- **Refines:** [ADR-029](ADR-029-banking-ledger-cards-and-paging.md) (payments next to transfers between my
  accounts), [ADR-027](ADR-027-one-app-database-and-split-on-room.md) (two more tables in `plaza.db`),
  [ADR-004](ADR-004-module-map.md) (`split:api` and `banking:api` grow, a graph bridge between them)
- **Amended by:** [ADR-036](ADR-036-banking-on-the-server.md): payments between real people, other banks
  and codes (by email) on the server; a Ukrainian IBAN also takes EUR and USD;
  [ADR-047](ADR-047-accounts-transfers-and-money-in-chat.md): payments are the module `transfers`;
  [ADR-054](ADR-054-bank-payments-in-split.md): a completed payment can be split with a group

## Context
Banking v1 moves money only between my own accounts. A bank client also pays other people: someone new by IBAN or
card number, or someone paid before. A payment, unlike a transfer, leaves the bank: the recipient's bank answers
later, and may refuse. Split already knows who I owe; paying that debt from Banking should settle it in Split.
Money stays simulated: no network, the recipient's bank is a simulation on the device.

### Recipients
1. Saved recipients only — the first payment to anyone has nowhere to start.
2. A new recipient by IBAN or card each time — no memory.
3. **Saved recipients, a new one by IBAN (ISO 13616 mod-97) or card number (Luhn), and the people of my Split groups
   as name suggestions** — chosen. Split exposes `SplitPeopleSource` in `split:api`; Banking presentation reads it.

### Settlement
1. Instant: completed when sent — nothing to show for a bank on the other side.
2. **Pending, debited at once; the simulated recipient's bank completes or rejects it after 3–6 seconds; a rejection
   refunds with a `refund` line** — chosen. The status is stored, so it survives a restart: `SimulatedRecipientBank`
   waits for the next due payment from the database (`settles_at`), not from memory. One account (Taras Bondar in the
   demo) is closed, to show a rejection.

### Fees and limits
1. Fees and daily limits — more rules, little to learn from in a demo.
2. **No fees, no limits; only the balance** — chosen.

### Confirmation
1. **A review step, and a one-time code from 10 000 UAH / 250 EUR (any amount in other currencies)** — chosen. The
   code reuses `PlazaCodeField`; it is shown on screen ("Demo: no SMS is sent"), lives 5 minutes, allows 3 tries and
   belongs to the payment's idempotency key. The repository checks it, not the screen.
2. A code for every payment — tiring for small amounts.

### Split
1. **"Pay from Plaza Banking" in Split's settle-up when I am the one who pays** — chosen. It opens Banking's send
   screen with the name, the amount and currency fixed, and a reference. The settlement is recorded in Split only
   when the payment completes, not when it is sent.
2. Record in Split on send — a rejected payment would leave a debt marked paid.

## Decision
- **Domain**: `Iban` (parse, check digits, country lengths), `RecipientAccount` (`BankAccount(iban)` takes UAH for
  `UA`, EUR for the euro area; `Card` takes any), `Recipient`, `Payment` with `PaymentStatus` and `PaymentRejection`,
  `PaymentRequest` (the `TransferKey` again as idempotency key), `PaymentConfirmation` thresholds. Payments go only
  in the source account's currency: no conversion.
- **Storage**: `banking_payment` (status, `settles_at`, `needs_delivery`, the reference) and `banking_recipient`
  (unique `(account_kind, account_value)`, ordered by last use); `banking_transaction.payment_id` links the debit and
  the refund line to their payment, so history rows open it and show its status.
- **Split ↔ Banking**: neither knows the other. Split calls `PayThroughBanking` (a `fun interface` in its
  presentation); Banking reports a completed payment to `CompletedPaymentHandler` (`banking:api`), retried until it
  answers `true` (`needs_delivery`). `SplitBankingBridge` in `app:graph` implements both: the reference is
  `split:<group>:<from>:<to>`, and the settlement is written with the payment's id as `SettlementId`, so a payment
  reported twice settles once.
- **Screens**: send money (form, review, code steps on one screen; system back walks the steps), payment details
  with a live status; Overview gets a Send button; history shows Payment / Refund lines and a status while not
  completed.

## Consequences
- After a lost answer and a changed form the bank answers `IDEMPOTENCY_CONFLICT`: the app opens the payment that was
  sent. The changed one isn't sent, and the key is never renewed: that could pay twice.
- The schema changed while `plaza.db` stays at version 1 (no migrations before release, ADR-027): an installed debug
  app needs its data cleared.
- A rejected payment's Split debt stays open: the user can pay again or record it by hand.
- A Split person's name is only a suggestion: the account number is still typed, since Split stores none.
- iOS-SwiftUI gets the send and payment screens in the SwiftUI catch-up; iOS-Compose shows them through the shared UI.
