# ADR-052: A subscription manager

- **Status:** Accepted
- **Date:** 2026-12-26
- **Amends:** [ADR-036](ADR-036-banking-on-the-server.md) (the server has card payments now),
  [ADR-045](ADR-045-tabs-and-account-page.md) (a mini-app's icon can show a number again)
- **Refines:** [ADR-004](ADR-004-module-map.md), [ADR-022](ADR-022-super-app-home-and-mini-app-registry.md) (one more mini-app)
- **Amended:** a closed card is noticed at once, see "Amendment 1"

## Context
People pay for streaming, music and a gym every month and lose track of what it adds up to. Plaza can show it, and, being a bank, pay it.
Paying on a date without anybody watching is also something the server doesn't do yet.

### What the mini-app does
1. Only keeps a list: quick, but close to what Budget is.
2. **Keeps a list and, where wanted, pays from a Plaza card** — chosen. About twice the work.

The payment is simulated: it neither renews nor cancels anything at the real service, and the app says so.

### Where subscriptions are kept
1. **On the server, with a copy in Room** — chosen. The server has to charge while the app is closed.
2. Only on the device, like Budget: nothing could be paid.

### How one is added
1. **From a catalogue of known services, or by hand** — chosen.
2. Only by hand: simpler, but every name and color is the user's work.
3. Found in the account's history: accounts on the server have no card payments yet, so there is nothing to find. Possible later.

### How the user hears of a charge
1. Notifications: come later, together with Firebase.
2. **Only in the app** — chosen for now. Whoever doesn't open Plaza isn't reminded.

## Decision
```
app:     subscriptions ──► accounts:api, rates:api, settings:api
server:  server/subscriptions ──► Ledger (server/common) ◄── server/accounts
```
Nobody knows Subscriptions. `feature/subscriptions` has `contract`, `domain`, `data`, `database`, `presentation`, `ui`.

### A subscription
- Name, amount in UAH, EUR or USD, period (week, month, three months, year), first date, category (Budget's preset keys), and the catalogue's service if it is one.
- **Dates are counted from the first one, not from the last:** the 31st becomes 28 February and then 31 March again. The
  server and the app's `data` use one rule from `contract`: `shared:kernel` knows no dates, and stays that way.
- The device's time zone is saved with it, so a day begins when it begins for the user.
- Deleting it leaves what was already paid in the account's history.

### The catalogue
- A table on the server, filled by a migration: name, category, color. A new service needs no new app. The app keeps a copy.
- No prices, because they differ and change.
- **Icons are in the app**, found by the service's id: single-color marks from [Simple Icons](https://simpleicons.org) on the
  brand's color. A service without one, also one newer than the app, has its first letter on the color instead.
- The set is CC0, but the marks still belong to their owners. Where a brand asks for permission first (Apple, Discord, Dropbox,
  GitHub, Uber and others) or isn't in the set, there is only the letter. `ICONS.md` next to the files lists the sources, and says
  that Plaza isn't affiliated with any of them. To take one out, delete its file and its line in `ServiceIcons.kt`.

### Totals
- A month and a year, every period converted to that length: a yearly one counts a twelfth per month.
- In the default currency from Settings, at today's rate, marked "≈". Without a rate there is one total for each currency.

### Paying
- The user turns it on for a subscription and chooses a card. **The card's account must be in the subscription's currency**, as with money
  between people: no conversion.
- A loop reads from the database what is due, like the other background work. With today as the first date the first charge comes within
  seconds, so it can be shown without waiting a month and without a faster clock.
- **Never twice:** `subscriptions_charge` has the subscription and the due date as its key, and is written in the transaction that moves
  the money. A crash, or a second server, can't repeat it.
- Turning it on never pays for earlier days. Any change to a subscription whose last charge failed tries that charge again at once.
- **After a long stop only the latest due date is charged**, not every one that was missed.
- Under the lock of the owner's money the server checks the card and the balance. The money is locked first, then the subscription.

| What is wrong | What happens |
|---|---|
| Not enough money, or the card is frozen | Tried again every hour for 3 days, then this date counts as missed. The next one is tried as usual |
| The card is closed, alone or with its account | Paying is turned off at once; the app asks for another card. See Amendment 1 |

- `Ledger` learns to find a card by id, and an entry can be a card payment with its card and category. The app already shows such lines,
  so they appear in the card's history and can be imported into Budget without a change there.
- No one-time code: the money goes to no person, and turning it on already needs the signed-in app.

### The app and the server
- `/v1/subscriptions`: `GET` for all of them with their latest charges, `PUT` and `DELETE` by an id the app makes, `GET` for the catalogue.
  There are few, so the list is always complete. `subscriptions_changed` tells the user's devices.
- Offline everything can be read. A change needs the network, as in the bank.

### In the app only
- "Soon" on top of the list: what is charged within 7 days, and payments that failed.
- The icon on the main screen shows how many are charged today or tomorrow or have failed. `MiniAppBadge` returns to `core:navigation` for
  this; Banking still knows no mini-app.

### Everything else
- The demo has subscriptions in every state and pays them itself.
- New tables on the server, and a new version of the app's database, both with migrations.
- **Android first.** iOS-Compose gets it through shared code. SwiftUI has it since 2026-12-26, with the same icons
  in its asset catalog.

### Two pull requests, each usable
1. The list, the catalogue, totals, "Soon" and the number on the icon.
2. Paying from a card.

## Consequences
- Accounts on the server get their first card payments. Finding subscriptions in the history becomes possible.
- A failed payment is noticed only when Plaza is opened, until there are notifications.
- The catalogue is changed by a migration.

## Amendment 1 (2026-12-28): a closed card is noticed at once
A card can be closed alone now ([ADR-046](ADR-046-closing-an-account.md) Amendment 1). Until this amendment a missing card was noticed only on
the payment day, which then counted as missed.

- Closing a card turns off paying for everything it pays, in the same transaction (`ClosedCardsListener`), and `subscriptions_changed` tells
  the user's devices. The next date, or the one that couldn't be paid yet, is written as missed because of the card, so the app says so.
- **Another card chosen before that date pays it as usual:** the missed entry goes away.
- What the card has paid stays paid.
- The check on the payment day stays, for a card closed between the two.
