# ADR-055: Savings and loans

- **Status:** Accepted
- **Date:** 2026-12-29
- **Amends:** [ADR-038](ADR-038-bank-products-on-one-ledger.md) (a savings account instead of a term deposit),
  [ADR-041](ADR-041-banking-is-the-main-screen.md) (a section for both on the main screen)
- **Refines:** [ADR-036](ADR-036-banking-on-the-server.md), [ADR-037](ADR-037-identity-check-and-first-account.md) (both need a
  confirmed identity), [ADR-046](ADR-046-closing-an-account.md) (what is in the way of closing), [ADR-047](ADR-047-accounts-transfers-and-money-in-chat.md)

## Context
The bank keeps money and moves it, but neither pays interest nor lends. ADR-038 made room for both on one ledger and left their
rules open. Money, incomes and rates are made up.

### How to save
1. A deposit for a fixed term, without access to the money until its end: the classic one, but another set of rules and dates.
2. **A savings account with a rate** — chosen. Money goes in and out at any time, interest comes every month.

### How a loan is approved
1. At once, within a fixed limit: simple, but nothing is decided.
2. **An application with income and employment** — chosen. The server answers after a few seconds. Once approved, the money goes
   straight to the person's account.

### Where they are in the app
1. **A section on the main screen, under the slider and its payment buttons** — chosen. The products are seen first, the screen gets longer.
2. Pages in the slider: less new UI, but more swiping.
3. Mini-apps: the main screen stays as it is, but the bank's own products are hidden.

A credit card comes later.

## Decision
```
app:     banking ──► loans:api, accounts        loans ──► accounts:api
server:  server/loans ──► Ledger (server/common) ◄── server/accounts
```
- **Savings belong to Accounts**: such an account has a balance and a history like any other, plus a rate.
- **Loans are a feature of their own**: `feature/loans` with `api`, `contract`, `domain`, `data`, `database`, `presentation`, `ui`, and
  `server/loans`. Accounts knows nothing of them.
- **The bank's day is Kyiv's**, for every customer: a due date doesn't depend on where a phone is.

### The savings account
- `accounts_account.kind = savings`, one in each currency, next to the current account in that currency, which has to be open.
  `deposit` from ADR-038 goes away: nothing has used it.
- Money moves only between the owner's accounts, with the transfer that exists. No card, no payments from it, and its IBAN is
  "no such recipient" to everybody else.
- **Interest** is counted for every day on the balance at its end (rate / 365), added up exactly, rounded once and paid on the 1st for the
  month before, onto the same account.
- It is calculated from the ledger's lines, so nothing has to run every day. After a long stop **every** missed month is paid.
  When the next interest is due is moved forward together with the money: never twice.
- The page shows the rate, what has been earned so far this month, when it is paid, and the history.
- **Closing** moves the balance and the interest earned until that day to the current account in the same currency.

| | UAH | EUR | USD |
|---|---|---|---|
| Savings, a year | 10 % | 2 % | 3 % |
| Loan, a year | 24 % | 9 % | 11 % |
| Loan amount | 5 000 – 500 000 | 200 – 20 000 | 200 – 20 000 |

The rates are in the server's tables. An open account and a loan keep the ones they started with.

### Applying for a loan
- **Asked for:** currency, amount, 6, 12, 24 or 36 months, monthly income in that currency, employment (employed, self-employed, retired,
  student, not working). The form shows the monthly payment and the total cost before it is sent.
- **Needed:** a confirmed identity and a current account in the currency. One open loan or application in each currency.
- **The answer** comes after three seconds, from a loop that reads what is due from the database, as in ADR-037. It follows from the
  rules alone, so every answer can be had on purpose:

| When | Answer |
|---|---|
| Another loan is overdue, or the person isn't working | Rejected, with the reason |
| All monthly payments together are up to 40 % of the income | Approved: the money is on the account at once |
| More than that, but a smaller amount would fit | An offer of that amount for 7 days: accept or decline |
| Not even the smallest amount fits | Rejected, with the reason |

- **A smaller amount is never paid out without a yes.** Payments of loans in other currencies are converted at the bank's rate; without a
  rate the application waits.
- An offer is in round numbers: steps of 100 UAH, 10 EUR or 10 USD. It ends early when another loan is paid out, because it was counted
  without that one. If the current account was closed in the meantime, the application is rejected.
- The income and the employment are erased with the answer; only the answer is kept.

### Paying it back
- **Equal monthly payments** (annuity), the first one a month after the money came. Days are counted from the start, not from the last
  payment, as in ADR-052. The last payment takes the odd minor units.
- One calculation for the server and the apps, in `contract`, with whole minor units and no floating point. 60 000 UAH for 12 months at 24 %
  is about 5 673.58 a month.
- **On the ledger** a loan is an account of kind `loan` with minus what is owed. Interest and payments are its lines, so the debt is
  their sum. Accounts in the app leave it out; Loans shows it.
- **The server takes the payment** from the current account in the loan's currency when the day comes. The loan and the payment's number are the key:
  never twice. Money is locked first, then the loan.
- **Paying off early**, all at once: what is owed plus the interest since the last due date. Paying a part early: later.

### Overdue
- If there isn't enough money, the server tries again every hour until the payment is made. "Pay now" tries at once.
- **When the due day is over the loan is overdue**: its card is red and says since when and how much. Several missed payments add
  up, and the oldest is paid first, each in full.
- No penalty and no extra interest: the loan is only marked, and no new one is given until it is paid. As soon as everything due is paid, it is
  on schedule again.

### What a loan holds in place
While a loan is open, neither the current account in its currency nor the profile can be deleted or closed. The savings
account holds its current account the same way.

### Screens
```
┌ slider: accounts and cards ─────────────┐
│ Savings and loans                       │
│  Savings · 10 %               25 400 ₴  │
│  Loan · 5 673 ₴ on 14 Jan     41 200 ₴  │
│  Loan · 95 € is overdue          850 €  │   red
│  + Open savings   + Get a loan          │
│ mini-apps                               │
│ recent payments                         │
```
- **Loan page:** what is owed, the next payment and its day, the state, the schedule with paid, next and overdue payments, "Pay now" when
  overdue, "Pay off early".
- Repaid loans stay in a list at the end of the application page.
- Offline everything can be read; opening, applying and paying need the network.

### Fixes this needs
`Ledger.openAccounts` and `findByIban` don't look at the kind of an account, and opening one compares the currency with all kinds.
All three get limited to current accounts, or money from another person could land on savings or on a loan.

### Test accounts
- `./gradlew :server:app:seedTestAccounts` empties the **local** database and fills it. It refuses any host but `localhost`, and isn't part of
  the server that runs.
- **It uses the real services with a clock that starts months ago** and walks to today: months of interest and a missed payment come from
  the same rules, not from rows written by hand. Dates are always relative to today.
- One password for all, in `docs/guides/run-server.md`. Codes are in Mailpit, as always.

| Account | What it has |
|---|---|
| `new@example.com` | Just signed up, identity not checked |
| `simple@example.com` | One account in UAH, nothing else: for applying and opening |
| `saver@example.com` | UAH, EUR and USD accounts with cards, savings in UAH and EUR with six months of interest |
| `borrower@example.com` | A loan on schedule, 5 of 12 paid, and a repaid one |
| `overdue@example.com` | Two missed payments and too little money for them |
| `lastpayment@example.com` | The last payment is tomorrow |
| `offer@example.com` | An offer of a smaller amount that waits for an answer |

### Everything else
- The demo has savings and a loan on schedule, and answers applications itself. It has no overdue loan: that would reject every new
  application. The test account `overdue@example.com` shows one.
- `loans_changed` in the live connection tells the user's devices. New tables on the server and in the app, both with migrations.
- Notifications about payments come together with Firebase.

### Pull requests
1. Savings: server, Android, iOS-Compose, the section on the main screen, and the test accounts without loans.
2. Loans on the server and in the app, the test accounts with loans, and both savings and loans in SwiftUI. One pull request, because the
   macOS runners are often not available and the iOS checks should have to pass only once.

## Consequences
- The current account is the only one others can pay to, which `Ledger` now says itself.
- Interest and due dates can't be seen moving within a minute: the test accounts and the demo show the later stages instead.
- An overdue loan has no consequences beyond its mark. Penalties would be a new decision.
- A credit card can use the overdue rules and the loop that takes payments.
