# ADR-054: A bank payment becomes a Split expense

- **Status:** Accepted
- **Date:** 2026-12-28
- **Refines:** [ADR-018](ADR-018-modal-routes-and-add-expense.md) (the expense form opens filled in),
  [ADR-026](ADR-026-budget-and-room-database.md) and [ADR-029](ADR-029-banking-ledger-cards-and-paging.md) (Budget's two imports
  can meet the same money), [ADR-030](ADR-030-banking-payments-to-other-people.md) (the way back: from the bank to Split)

## Context
I paid for the whole table, and the payment is already in the bank's history. Today its name and amount are typed again in Split.

### How payments are moved
1. **One at a time, through Split's own expense form, filled in** — chosen. Who takes part and how it is shared is set before saving.
2. A list with checkboxes, like Budget's import: faster after a trip, but every expense is split equally and corrected later.

### Which payments
1. Card payments only: on the real server only subscriptions make them, so there would be almost nothing to move.
2. **Card payments and completed payments to people** — chosen.

### The link between the two
1. **The expense keeps the payment's id** — chosen. The bank says "In Split", and a payment can't be added twice by accident.
2. No link: no migration, but duplicates.

### Another currency
1. **Converted at today's rate, and the amount can be changed** — chosen.
2. Only groups in the payment's currency: exact, but a payment in euros can't go to a group in hryvnias.

## Decision
### On the screen
- A card payment in an account's or a card's history opens a sheet with its details and **"Split with a group"**. A completed payment to
  a person has the same button on its own screen.
- The button opens a list of my groups, with "Create group" in it, then the expense form: the title is the merchant, or the payment's
  purpose, or else the person's name; I am the payer; everybody shares equally. Nothing is saved before "Save".
- A payment that is already in Split says so with the group's name, and the button opens that group instead.
- **Not offered:** transfers between my accounts, money in, payments that are pending, held or rejected, and payments that settled a
  Split debt, because that debt would be counted twice.
- In another currency the form shows the original amount and that today's rate was used. Without a rate (offline) the amount is
  left empty to type.

### In the code
- **Split doesn't know the bank.** `SplitRoute` gets the choice of a group and an optional payment for `AddExpense`: id, title, amount.
- `split:api` gets a read-only source of the payments Split already has, as an expense or as a settled debt. Accounts and Transfers
  read it, and open Split through `OpenSplit`, an interface that `app:graph` implements.
- Split's presentation reads `rates:api` for the conversion, as Budget does.
- **Storage:** `split_expense.bank_payment_id`, empty for most, with a unique index: one payment is one expense. It is the ledger line's id
  for a card payment and the payment's id for one to a person. Version 10 of the database, with a migration that keeps the groups.
- Editing the expense keeps the link; deleting the expense or its group frees the payment.

### Budget
A card payment can now reach the budget twice: whole, from the bank, and as my share, from Split. Each of Budget's two imports shows
such a line as "already in the budget through the other one" and doesn't select it by itself. It can still be selected by hand.

### Pull requests
1. Android and iOS-Compose: everything above.
2. SwiftUI: the same.

## Consequences
- Changing the amount in Split doesn't touch the bank, and the rate isn't stored with the expense.
- One payment can't be divided between two groups.
- Signing out erases Split's groups, and the links with them, until Split sync (ADR-053). That work has to carry
  the payment's id and return it only to the person who made the expense: the other members must not learn it.
