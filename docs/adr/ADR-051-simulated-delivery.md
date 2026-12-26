# ADR-051: A simulated delivery service

- **Status:** Accepted
- **Date:** 2026-12-26
- **Amends:** [ADR-050](ADR-050-marketplace.md) (a purchase can be sent, not only handed over in person)
- **Refines:** [ADR-032](ADR-032-server-foundation.md) (one more server module)

## Context
In the marketplace two people have to meet, or trust the seller's word that something was sent. A delivery service helps with both: the
thing can come from another city, and somebody other than the seller says where it is. There is no contract with a real carrier, so ours
only pretends, but the rest of the app must not notice.

### Where the simulation lives
1. **A module of our server with its own tables, behind an interface** — chosen. A real carrier would be another implementation.
2. Inside the marketplace: less code, but its rules and the simulation grow together.
3. A separate server with an API and webhooks: closest to a real carrier, and one more thing to run for a pretence.

### Where a parcel goes
1. **To a parcel locker from a table in the database** — chosen. Nobody tells the seller or us a home address.
2. To an address: needs an address form, its checks and its protection.

### How a parcel moves
1. **By itself, on a faster clock** — chosen. The whole way takes under two minutes, and the speed is a setting.
2. By buttons for a tester: exact, but nobody sees it move.
3. In real time: days until anything can be shown.

Delivery is free for now. A price would have to be held together with the thing's, and go to somebody else than the seller.

## Decision
```
server/marketplace ──► DeliveryService (server/common) ◄── server/delivery
server/delivery    ──► ParcelListener  (server/common) ◄── server/marketplace
```

### The delivery service
- **`delivery_locker`** has 40 lockers in 11 cities, filled by the migration. The streets are real, the lockers are not. A search looks for
  every word in the id, city and address, without diacritics, and knows the cities' Ukrainian names.
- **`delivery_parcel`** knows a number, a locker and a status, but no people: only the marketplace knows whose it is.
```
announced ──► accepted ──► in_transit ──► ready ──► collected
    │                                       └─────► returned     not collected in 3 days
    └──► cancelled                                               the order was over before
```
- A loop reads from the database which parcels are due, so a restart loses nothing. `PLAZA_DELIVERY_STEP_SECONDS` (40) is the time
  from accepted to in transit, and from there to the locker. The 3 days to collect are not shortened.
- After a move the parcel waits to be told about until `ParcelListener` has heard of it: news may come twice, but is never lost.

### In a purchase
- "Buy" opens a screen first: meet the seller, or choose a locker. Then comes the same payment sheet.
- **The choice travels with the payment** as `heldTerms`, a text that Transfers keeps and passes on without understanding it, like `heldFor`.
  So order and parcel begin in the transaction that holds the money: no parcel without money, and none to a locker that isn't there. The
  alternative, a request to the marketplace before or after the payment, leaves choices without an order, or orders without a choice.
- An order gets the status `shipped` between `paid` and `handed_over`:
```
        seller: put into a locker      buyer: opened the locker        buyer: received
   paid ─────────────────────────► shipped ─────────────────► handed_over ──────────► completed
    │ either cancels, or 7 days      │ not collected             │ seller cancels      or 3 days
    └────────────────────────────────┴──────────┬────────────────┘
                                            cancelled
```
- **Nobody can cancel what is on its way.** It ends with the buyer, or back with the seller; then the buyer gets the money back.
- The time to confirm is 3 days and not 14, and begins when the buyer has opened the locker: this the service knows by itself.
- If a parcel never arrives anywhere, the money goes back after 30 days.
- The parcel is locked last: money, order, listing, parcel.

### The app
- Orders in Room get the parcel's columns (version 6). The app shows its number, locker and every step with its time, live.
- The demo has lockers and couriers of its own, and one parcel that waits to be collected.
- iOS-Compose has it through shared code, SwiftUI since 2026-12-26.

## Consequences
- The buyer's money no longer depends on the seller's word alone: without a collected parcel the seller gets nothing.
- Some of it still does. The simulation believes that something was put into the locker, and nobody looks inside: an empty box, or
  the wrong thing, needs disputes. So does a meeting in person.
- Lockers are changed by a migration. A real carrier would bring its own list, prices and tracking numbers.
