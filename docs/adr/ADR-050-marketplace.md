# ADR-050: A marketplace between people

- **Status:** Accepted
- **Date:** 2026-12-25
- **Amends:** [ADR-047](ADR-047-accounts-transfers-and-money-in-chat.md) (money can be held between two people),
  [ADR-035](ADR-035-chat-between-accounts.md) (a conversation can start without an email)
- **Amended by:** [ADR-051](ADR-051-simulated-delivery.md) (delivery to parcel lockers)
- **Refines:** [ADR-004](ADR-004-module-map.md), [ADR-022](ADR-022-super-app-home-and-mini-app-registry.md) (one more mini-app)

## Context
Plaza has people, a chat and money, but nothing that needs all three. A marketplace does: somebody offers a thing, somebody else
asks about it and pays. It needs only our server and the app.

First version: listings with photos, search, writing to the seller, buying. Not in it: favourites, delivery, reviews, disputes, push.

### How a purchase is paid
1. **The money is held until the buyer confirms receipt** — chosen. Protects both; an order has a life of its own.
2. A plain transfer to the seller: less work, but the buyer has nothing in hand if the thing never comes.

### How the app shows the listings
1. **Pages from the server, the last ones kept in Room** — chosen. The feed opens offline. Search and filters need the network.
2. Only online: less code, an empty screen without a connection.
3. A complete copy, as in Chat: other people's listings have no end.

### Where the server keeps photos
1. A folder behind an interface: light on the database, but a second place to back up and to clean.
2. **PostgreSQL, as in the identity check** — chosen. A listing and its photos are deleted together, and there is nothing new to run.
   The database grows: about 2 GB for 1000 listings with five photos.
3. Object storage (S3): right for a deployed server with many photos, one more container until then.

### Who creates the order
1. **Transfers holds the money and asks the marketplace in the same transaction** — chosen. No order without money, no money without
   an order, and the payment sheet with its code for large amounts stays the only one.
2. The marketplace creates an order, the app pays it afterwards: unpaid orders keep things from other buyers and need cleaning.
3. The marketplace has its own payment form: a second way to move money, with the same rules written twice.

## Decision
```
marketplace ──► transfers:api, chat:api, accounts:api
```
Nobody knows the marketplace. `feature/marketplace` has `contract`, `domain`, `data`, `database`, `presentation`, `ui`;
`server/marketplace` has its routes, rules and tables. On the main screen it is an icon like the other mini-apps.

### Listings
- Title (80 characters), description (4000), price in UAH, EUR or USD, category, new or used, city, 1 to 8 photos.
- States: `active`, `reserved` (somebody has paid), `sold`, `removed`. A reserved one can't be edited or removed. A sold one can be
  removed, but keeps its photos: the order still shows one.
- **Selling needs an open account in the currency of the price**, so there is somewhere for the money to go.
- **Search** is in title and description with PostgreSQL's `pg_trgm`: it finds parts of words in any language, while PostgreSQL has no
  Ukrainian dictionary. Filters: category, price with its currency, new or used. Order: newest, or cheapest within a currency.
- **Pages** go by the last listing seen, not by number: a new listing doesn't shift the next page.
- **In the app** every page of the unfiltered feed is written to Room, up to 200 listings. Without a connection those are shown,
  with a note that they may be old. My listings and my orders are kept completely, and followed from the start of the app: a buyer
  may come while its owner is on another screen.

### Photos
- Chosen in the system's photo picker, which needs no permission. The app makes two JPEGs of each: 1600 px (1 MB at most) and 400 px
  (100 KB) for lists. Making them anew also drops the place where the photo was taken.
- `PUT /v1/marketplace/photos/{id}` before the listing is saved; the listing then names its photos in order. One that no listing
  names within a day is deleted. As in ADR-039 the server checks the size and the first bytes, and decodes nothing.
- A table of their own, so a query of listings never reads them. A photo never changes under its id: the app may keep it forever.
- Coil 3 loads them, with the client that adds the access token: `core:images` asks for the client on every request, because a demo
  may start or end while Coil lives on. Screens only see `PlazaPhoto` of the design system. Sign-out deletes the pictures from the device.
- Coil stays at a version built with our Compose Multiplatform: a newer one raises Compose for the whole app without a word.

### Writing to the seller
- **`chat:api`** is new: `ChatRoute` moves there, and `DirectChats` opens the conversation with a person by id. The marketplace opens it
  with a text to start from, which the buyer can change: "Hello! Is "…" still for sale?".
- **Such a conversation tells nobody's email.** Until now each side got the other's. `PersonResponse.email` becomes optional, and only
  whoever typed the address gets it, which the server remembers per member. Conversations that exist stay as they are.
- `POST /v1/chat/people/{id}/conversation` opens it, the same one every time; the app asks only when it has none yet. The other person
  hears of it from the first message.
- Starting one counts towards the same limit as adding by email.

### Buying
```
            seller: handed over          buyer: received
   paid ───────────────────────► handed_over ──────────► completed   money to the seller
    │ either cancels                 │ seller cancels
    └───────────────┬────────────────┘
                cancelled                                             money back to the buyer
```
- `TransfersRoute.PayHeld` opens the payment sheet with the seller, the amount and what it is for. The app makes the order's id, which is
  the payment's too, and keeps it until the order appears, so a lost answer can't pay twice.
- **Server:** Transfers writes a pending payment, as for another bank, and calls `HeldPaymentListener.onHeld` (`server/common`) in the
  same transaction. The marketplace checks that the listing is active and seller and price are right, reserves it and writes
  the order, or refuses, and then no money has moved. Of two buyers one gets it. `accepts` asks the same before a code is emailed.
- The marketplace ends the hold through `HeldPayments.end` (`server/common`, implemented by Transfers). It decides under the locks
  whether the money is released or refunded, in the transaction that changes the order. Locks are always taken in one order: money,
  order, listing.
- **Nobody waits forever:** not handed over in 7 days, the money goes back; not confirmed in 14 days after that, it goes to the seller.
  The order says the date. A loop reads what is due from the database, as for payments to other banks.
- **Money on its way holds its people:** neither account can be closed, and neither profile deleted, until the order is over. Accounts and
  Auth ask `UnsettledMoney` (`server/common`), which Transfers implements.
- A cancelled order puts the listing back as `active`; after a completed one it is `sold`.
- A held payment is no message in the chat: it is about the order, and the order shows it.

### Everything else
- `marketplace_changed` in the live connection tells both people's apps that an order has changed.
- **The demo** has listings with photos (CC0, in `app/demoPhotos`), a seller who answers, and an order in each state.
- New versions with migrations: the server's tables, and the app's database.
- **Android first.** iOS-Compose gets it through shared code, with a photo picker of its own. SwiftUI has the listings since
  2026-12-26: `ServerImages.read` gives it the pictures as bytes, through the same client and a cache that sign-out clears.

### Three pull requests, each usable
1. Listings with photos, the feed, search, my listings. **Done**; the photo picker for iOS is written, but not built or tried yet.
2. `chat:api` and writing to the seller. **Done.**
3. Holding money, orders, deadlines. **Done.** The SwiftUI app shows held and returned payments, but has no marketplace yet.

## Consequences
- Without disputes a seller can say "handed over" and send nothing: the buyer has 14 days to write, but nobody decides. Disputes are the
  first thing to add.
- The server trusts the app to have removed the place from a photo: another client could send one that has it.
- Anybody signed in sees every listing with the seller's name. Nothing checks what is sold.
- Moving photos out of PostgreSQL later touches one class and needs a one-time copy.
