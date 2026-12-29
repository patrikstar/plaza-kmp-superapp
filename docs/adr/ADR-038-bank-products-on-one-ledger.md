# ADR-038: Bank products on one ledger

- **Status:** Accepted
- **Date:** 2026-12-22
- **Amended by:** [ADR-055](ADR-055-savings-and-loans.md): a savings account instead of a term deposit
- **Refines:** [ADR-029](ADR-029-banking-ledger-cards-and-paging.md) (a balance is the sum of its lines),
  [ADR-036](ADR-036-banking-on-the-server.md) (accounts on the server)

## Context
Deposits, loans and credit cards are planned. Today an account is always one for everyday money with a card. The model should have
room for the others before more data and screens depend on it.

### How products are kept
1. A table and a ledger for each product: every transfer between them, and every history, would be written several times.
2. **An account of another kind on the same ledger** — chosen. A deposit or a loan is an account with terms; interest and
   repayments are ordinary lines, so the balance is still the sum of the lines.

### How many accounts for everyday money
1. Several in one currency, one of them the main one: another choice for the user, and a setting to explain.
2. **One in each currency** — chosen. Savings will be a deposit and debts a loan, so a second one has no purpose. It is
   also clear where money for a person, not for an IBAN, arrives.

## Decision
| Kind | Balance | Card | Comes with the product |
|---|---|---|---|
| `current` | zero or more | debit, any number (ADR-041) | now |
| `credit` | below zero, down to a limit | credit | limit, rate, smallest payment |
| `deposit` | zero or more | none | rate, term, end date |
| `loan` | minus what is owed | none | rate, term, schedule |

- `banking_account.kind` says what an account is. Only `current` exists.
- **Whether a card is debit or credit follows from its account's kind** and isn't stored: they can't disagree.
- Terms get tables of their own together with their product. Their rules aren't decided, so nothing is prepared for them.
- An app leaves out accounts of a kind it doesn't know: an old one keeps working when a new product appears. An
  update that knows the kind has to load them again.

## Consequences
- Accounts that are open already stay, also several in one currency. The rule is for new ones
  (409 `banking.account.currency_taken`).
- `requireFunds` in `BankingService` is the one place that knows how much can be spent; credit limits go there.
