# ADR-056: Tickets

- **Status:** Accepted (Amendment 1: cinema, 2027-01-02)
- **Date:** 2027-01-01
- **Amends:** [ADR-036](ADR-036-banking-on-the-server.md) (a card payment the user makes, and its refund)
- **Refines:** [ADR-004](ADR-004-module-map.md), [ADR-022](ADR-022-super-app-home-and-mini-app-registry.md) (one more mini-app)

## Context
A mini-app that sells tickets: search, a seat on a plan, paying with a Plaza card, and a QR ticket that opens without a connection.
Plaza has no screen yet where many people want the same thing at the same moment, and no plan drawn on a canvas.

There are three kinds of tickets: trains, cinema, concerts. Trains, films and concerts are made up, and the app says so.

### How the kinds fit together
1. **One mini-app, one kind after another, trains first** — chosen. Holding, paying, refunds and tickets are written once. A train needs no
   pictures, and its plan is the simplest.
2. All three at once: one long wait, and the common part is guessed before any of them works.
3. Three mini-apps: simple each, but the same order and payment three times.

### How a seat is bought
1. **Held for 10 minutes, paid by card, refundable until the start** — chosen.
2. The same without refunds: less work, but a ticket can't be given back.
3. Paid at once without a hold: somebody may take the seat while the user chooses a card.

### Where trains and seats come from
1. **Our server, with simulated passengers** — chosen. Seats are taken while one looks.
2. Our server alone: the plan changes only when a second account buys.
3. Real timetables (GTFS): depends on somebody else's data, and the seats would be made up anyway.

### Who describes a plan
1. **The server sends it: sections, seats with their place, and shapes around them** — chosen. One drawing for a carriage, a hall and a
   stadium; a new plan needs no new app.
2. The app knows every plan by its id: smaller answers, but a new hall needs a release on every client.

## Decision
```
app:     tickets ──► accounts:api
server:  server/tickets ──► Ledger (server/common) ◄── server/accounts
```
Nobody knows Tickets. `feature/tickets` has `contract`, `domain`, `data`, `database`, `presentation`, `ui`.

### Common to all kinds
- An **event** is what a ticket is for: one train on one day, one showing, one concert. It has a kind, a title, a start with its time zone,
  a plan, and a price for each class of seats. Only the search and the event's details differ between the kinds.
- A **plan** has sections (carriages, later sectors). Each names its layout: seats with coordinates, size, number and class, plus shapes
  such as a table, a wall or a screen. Equal carriages share one. It never changes under its id, so the app may keep it. Which seats are taken is a separate, small answer.
- An **order** has 1 to 4 seats of one event. Each seat becomes a ticket.
- **No names on tickets:** nothing personal to ask for or protect.

### Holding and paying
```
          card payment            refund, before the start
   held ───────────────► paid ───────────────────────────► refunded
    └──► expired      10 minutes, or the user goes back
```
- Seats are chosen on the phone. "Continue" holds **all of them or none**; the answer names those that are gone.
- **A seat is taken once:** the event and the seat are the key of `tickets_taken_seat`, whoever takes it: a hold, an order or a simulated
  passenger.
- One hold per person at a time. A new one ends the old one, so nobody blocks a whole carriage.
- The answer says how many seconds are left, and the app counts them down from there: a phone's clock may be wrong.
- **The app makes the order's id**, and every request can be repeated. A lost answer can't pay twice.
- **Paying** writes an `EntryKind.CardPayment` and turns the hold into an order, in one transaction. The card's account must be in the
  event's currency, as with subscriptions. A frozen card, too little money or an expired hold is refused, and no money has moved.
- No one-time code, for the reason in [ADR-052](ADR-052-subscriptions.md): the money goes to no person.
- Locks are taken in one order: money, events, then the order. Expired holds are found by a loop in the database; one that is late can't be paid
  anyway, because paying compares the time itself.
- The payment shows up in the card's history and can be imported into Budget as Transport (a train) or Entertainment.

### Refunds
- The whole order, until the event starts, in full. The seats are free again at once.
- The money goes to the open current account in that currency, also when the card has been closed since. Without such an account the
  refund is refused, and the app says to open one.
- It is an `EntryKind.Refund` without a payment to another person, which the history can already show. What was imported into Budget stays there.

### Tickets
- "My tickets" has coming and past ones, complete in Room. They open without a connection, with the QR code.
- The code holds `plaza://tickets/<number>` with 128 random bits. It is drawn on the phone from the text, so there is no picture to load.
- `QrCode` moves from Split to `core:designsystem`, and both use it.
- Nobody checks tickets in this version. Searching, buying and refunds need the network.

### The plan on the screen
- Drawn on a `Canvas`; a tap finds the seat by its coordinates. Free, taken, mine and the class differ by shape and mark, not only by color.
- A canvas is silent to TalkBack and VoiceOver, so the same seats can also be chosen from a list.
- **Live:** whoever has opened a plan is remembered in memory for 10 minutes, like the live connections themselves. `tickets_seats_changed`
  tells them to ask for the taken seats again, at most once a second. A chosen seat that somebody takes drops out with a message.

### Trains
- Direct trains between cities, without stops on the way: a seat sold for a part of the way would be a different problem.
- Cities and the timetable are in tables filled by a migration. Tickets are sold for the next 30 days. A train on a day gets its row, prices
  and passengers when somebody searches for it first: making all of them ahead would be over a hundred thousand taken seats that nobody
  looks at. One without orders is deleted a day after it has left.
- Two kinds of carriages: seats, and compartments with lower and upper berths. Prices in UAH.
- **Simulated passengers** take 20 to 70 % of a new train. While somebody looks at its plan, every few seconds one more seat is taken or
  given back, up to 85 %. `PLAZA_TICKETS_STEP_SECONDS` (4) is the speed. They never touch a seat that a person holds.

### Cinema and concerts, later
Each begins with an amendment to this ADR. What is known now:
- **Cinema:** films and their showings instead of a search by cities, one hall as one section. Posters are drawn by the app, since real ones
  belong to somebody.
- **Concerts:** first the whole venue, then a sector, with zoom. Standing places have no number, so they are counted instead of taken by seat.

### Everything else
- `/v1/tickets`. `tickets_changed` tells the user's devices about an order.
- Deleting the profile deletes its tickets and frees the seats, without a refund.
- The demo has its own trains and passengers, one coming trip and one past one.
- New tables on the server and in the app, both with migrations.

### Pull requests
1. Server: trains, plans, holds, payment, refunds, simulated passengers.
2. App: everything for trains on Android and iOS-Compose, and the demo.
3. SwiftUI for trains, with its own drawing of the plan. **Trains are complete on all clients.**
4. Cinema: server, Android, iOS-Compose.
5. Concerts: server, Android, iOS-Compose.
6. SwiftUI for cinema and concerts.

## Consequences
- The server gets a card payment that other mini-apps can copy, such as food delivery.
- The common part is shaped by trains alone. Standing places will change it, which is why they are described above.
- Who looks at a plan is known to one server only, like the live connections.
- Without notifications nobody is reminded of a trip.

## Amendment 1 (2027-01-02): cinema

Holding, paying, refunds, "My tickets" and the live plan stay as they are. New are the films, a hall, and a plan that is wider than a phone.

### How one gets to the films
1. **A switch "Trains / Cinema" at the top of the first screen** — chosen: one tap, and the held seats, the next event and "My tickets"
   stay common. The app remembers the last choice.
2. A first screen with a tile for each kind: more room for concerts, but one more tap every time.

### Where the films are shown
1. **One made-up cinema with three halls** — chosen: films first, no city to choose.
2. A cinema in each of several cities: closer to life, but one more choice and many more showings that look the same.

### A hall on a phone
A row has up to 16 seats. At 48 dp each it is twice as wide as a phone.
1. **The whole hall at first, then zoom** — chosen: a tap on the small plan or two fingers bring it closer, and a seat can be chosen only
   when it is big enough for a finger. Concerts need the same.
2. Full size at once, scrolled both ways: less work, but one doesn't see the hall and where the screen is.
3. Halls of 7 seats in a row: no zoom, and no cinema looks like that.

### Posters
1. **Drawn by the app** — chosen: the server sends two colors and a motif from a short list. Sharp at any size, nothing to load, works in
   the demo.
2. Generated pictures in the server, like the demo photos of Marketplace: richer, but files to keep and load.

### Decision
- **Films:** eight made-up ones in a table filled by a migration: title and description in English and Ukrainian, genre, minutes, age limit,
  poster. They are on for 7 days, today included.
- **Screens:** films → a film with its days and showings (time, hall, price from, free seats) → the same seats, checkout and ticket as for a train.
- **An event** of the kind `film` has `film` instead of `train`: the film's id, the hall, when it ends. A showing gets its row, prices and
  visitors when somebody opens that day of the film first, as a train does.
- **A hall is a plan with one section.** New shape `screen`, new classes `standard` and `comfort` (the last rows). A seat gets an optional
  `row`, and its id then has it too; a ticket says "Row 5, seat 12".
- A hall is never turned: the screen is at the top. Only carriages are.
- The list for screen readers is grouped by rows.
- Visitors are simulated like passengers. Refunds are possible until the film starts. Budget imports the payment as Entertainment.
- An app that doesn't know a kind shows its orders with the title and the time.
- Tables in the app and on the server change with migrations. The demo gets films and one coming showing.

### Pull requests
Cinema stays one: server, Android and iOS-Compose. SwiftUI comes with concerts, as planned.
