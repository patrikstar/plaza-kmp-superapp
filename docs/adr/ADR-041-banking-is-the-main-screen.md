# ADR-041: Banking is the main screen

- **Status:** Accepted (amended: recent transactions, see "Amendment 1"; personal header, see "Amendment 2";
  accounts before cards, see "Amendment 3"; more cards for an account, see "Amendment 4"; tabs,
  see [ADR-045](ADR-045-tabs-and-account-page.md))
- **Date:** 2026-12-23
- **Amended by:** [ADR-047](ADR-047-accounts-transfers-and-money-in-chat.md): Banking is only this screen; accounts, cards and transfers have
  modules of their own; [ADR-055](ADR-055-savings-and-loans.md): savings and loans under the slider
- **Amends:** [ADR-022](ADR-022-super-app-home-and-mini-app-registry.md) (Home goes; the `MiniApp` registry stays)
- **Refines:** [ADR-008](ADR-008-navigation.md) (tabs), [ADR-025](ADR-025-settings-and-typed-datastore.md) (where the gear
  is), [ADR-029](ADR-029-banking-ledger-cards-and-paging.md), [ADR-037](ADR-037-identity-check-and-first-account.md),
  [ADR-040](ADR-040-intro-sign-up-and-demo.md) (what sign-in and the demo open)

## Context
Home was a grid of equal tiles, so the money was always one more tap away. Deposits, loans and credit cards come next, and
all of them belong to Banking: they need a place people see first.

Options considered:
1. Home with balances above the tiles: little work, but the products stay inside a tile, and every way leads through Home.
2. Four tabs (Money, Chats, Services, Profile), each with its own back stack: room for everything, but `Navigator` and the
   shell have to be rebuilt.
3. Five tabs like a classic bank: a "Products" tab with nothing in it yet, and the mini-apps move to "More".
4. **Banking is the main screen, the mini-apps are small icons on it** — chosen. One screen less, and the money is there
   at once. `Navigator` keeps its one back stack.

## Decision
- **`BankingRoute.Overview` is the root while signed in.** Sign-in, the demo, a stored session and "Open the bank" after the
  identity check all lead there. A new account gets the identity check on top. Back on the main screen leaves the app.
- **Order:** cards, mini-apps, accounts, recent. The icons are one row that scrolls sideways when it doesn't fit.
- **The mini-apps don't wait for the bank.** They are there while the accounts load, when loading fails and when there is
  no account yet: nothing else leads to them. A failed load is shown inline, as on any root screen (ADR-017 Amendment 2).
- **Banking still knows no other feature.** `OverviewViewModel` takes `List<MiniApp>` and `List<MiniAppBadge>`, the assemblers
  pass the titles and icons to `bankingEntries(miniApps = …)`, and the gear calls `OpenSettings`, which the app graph
  implements. Banking itself is no `MiniApp` any more.
- `feature/home` is deleted, and `MiniAppTile` becomes the smaller `MiniAppShortcut`.

## Amendment 1 (2026-12-23): recent transactions
Under the accounts, "Recent" shows the three newest transactions over all accounts: the screen ended half empty, and what
happened last is what people open a bank for.
- Built from the pages and change signals the history already uses (`observeRecentTransactions` in presentation): no new query,
  no change on the server. It shows both lines of a transfer between my accounts, as the ledger has them.
- A line opens its payment, or else its account's history. Accounts don't wait for it; with nothing to show there is no header.

## Amendment 2 (2026-12-23): personal header
"Banking" said nothing the cards don't say. The main screen now starts with the app's logo, a greeting for the time of the
day and the first name (`PlazaAppBar.Personal`, [ADR-017](ADR-017-screen-template-and-ui-patterns.md) Amendment 5).
- **The header opens Settings; the gear is gone** from this screen. The whole header is the button, not only the logo.
- **The dots of the logo without their circle, not an avatar with initials:** right above the rounded tile of an account
  the circle was one shape too many and drew the eye away from the money.
- The name comes from `feature:auth:api` (`SignedInUserSource`), a new public surface of Auth: Banking still knows no more of it.
- The first name is the first word of the full name: the profile has no separate one.
- The "Cards" caption is gone: the cards explain themselves and start higher.

## Amendment 3 (2026-12-23): accounts before cards
The slider showed cards with their account's balance on them, as if the money were on the card. In a European bank the account
comes first and cards are linked to it; that is also how the server has it (ADR-036, ADR-038).

Options considered:
1. **One slider: every account, then every card** — chosen. One gesture for everything, and a card is still one swipe away.
2. Only accounts in the slider, with the cards of the one in front under it: the link is plain to see, but two rows of cards
   push the payments down.

- **Order:** the slider, mini-apps, then the four newest transactions of the page in front, with "All" for the rest. The list
  of accounts and "Recent" over all accounts (Amendment 1) are gone: both said the same again.
- **Only an account shows a balance.** A card says which account it pays from; under it is only what it paid
  (`TransactionQuery.cardId`), and "All" opens that card's history (`BankingRoute.AccountHistory.cardId`). The bank has no card
  purchases yet, so outside the demo that list is empty and says so.
- **Names:** the account in hryvnias is the "Regular account", one in another currency a "Currency account". The demo and the first
  account from the server are called so; people name the others themselves. Names can repeat, so the currency stands next to
  them, also on a card.
- "Open another account" is a page after the last account, while there is a currency without one. An account that was just
  opened comes to the front.
- **Euros, dollars, hryvnias:** accounts are in this order in every list (`AccountRules.inDisplayOrder`), cards in the order of
  their accounts. The bank's own order is only when they were opened.
- An account shows no currency tile: its code and the amount say the same.
- **Transfer and Send start from the account in front**, for a card from the account it pays from.
- The transactions of every page are read at once: a swipe never waits. Which page is in front is only the UI's business.
- An account still has one card; Amendment 4 changes that.

## Amendment 4 (2026-12-23): any number of cards for an account
Every account came with exactly one card, whether its owner needed it or not, and there was no way to a second one.

Options considered for the way to a new card:
1. **A "+" page after the last card** — chosen. The same as for accounts, and there also when there is no card yet.
2. A button on the account's page: closer to the account, but one more target on a page that is a button itself.

- **An account opens without a card**, also the first one after the identity check. Cards that exist stay.
- **`PUT /v1/banking/cards/{id}`** issues one: virtual, free, and it works at once. The app makes the id once per sheet
  (ADR-036), so a retry issues one card. It needs a confirmed identity: the holder's name comes from there.
- **The user chooses the account, Visa or Mastercard and, if wanted, a name** (20 characters) that tells the cards of an
  account apart. The name is on the card, in its history's title and in what a screen reader says.
- **No limit** on the number of cards. A real bank would have one; this one has nothing to lose by it.
- `changes` returns every card: in the order of the accounts, those of one account in the order they were issued.
- Card numbers start with `400099` (Visa) or `555599` (Mastercard); a payment to either stays inside Plaza.
- A new card comes to the front of the slider, like a new account.
- An account is closed together with its cards ([ADR-046](ADR-046-closing-an-account.md)); closing only a card is its Amendment 1.

## Consequences
- A new mini-app is still its modules, one `MiniApp` binding and one appearance.
- A new bank product gets its section on this screen.
- Older ADRs say "Home": it is this screen now.
- Tabs remain possible: this screen would be the first tab's root.
- Android; iOS-Compose gets it through shared code, not built while iOS is paused. SwiftUI comes with its catch-up.
