# server/*

Ktor modular monolith (ADR-032), plain Kotlin/JVM (`plaza.server`). Run it: `docs/guides/run-server.md`.
- `app/`: assembler. `Main` starts Netty, `serverModule` is the Koin graph, `ServerConfig` reads `PLAZA_*` environment
  variables with defaults for `compose.yaml`. No settings anywhere else, no secrets in git.
- A feature is a module next to `app` (`server/auth` ↔ `feature/auth`, `server/accounts` ↔ `feature/accounts`,
  `server/transfers` ↔ `feature/transfers`, `server/chat` ↔ `feature/chat`, `server/kyc` ↔ `feature/kyc`,
  `server/marketplace` ↔ `feature/marketplace`, `server/subscriptions` ↔ `feature/subscriptions`,
  `server/loans` ↔ `feature/loans`,
  `server/tickets` ↔ `feature/tickets`, `server/split` ↔ `feature/split`): routes → service → store. It exposes a Koin
  module and an `Application.<name>Feature()`; everything else is `internal`.
- `common/`: errors, the signed-in user, `UserDirectory` (Auth's users for other features), `FirstAccount` (Accounts', for
  KYC), `VerifiedIdentities` (KYC's, for Accounts), `Ledger` (Accounts', the only way to move money), the listener for money between people (Chat's, ADR-047),
  `ClosedCardsListener` (Subscriptions', ADR-046), `DeletedProfilesListener` (Split's, ADR-053), `OpenLoans` (Loans', ADR-055), `ExchangeRates` (Transfers'), emails, hashing of codes and
  `LiveConnections` (signals to the connected apps). A service fails with `ApiException`, which becomes Problem Details
  (ADR-009). Routes behind `authenticate(ACCESS_TOKEN)` ask `call.signedInUser()` who is calling.
- Requests and responses live in `feature/<name>/contract`. One that carries a password, code or token is a plain
  class (personal data, too), so `toString()` can't put it into a log.
- Sees only `shared:kernel` and `contract` modules, never client code (`ServerRulesTest`).
- Schema changes: a new SQL file in the owning module's `src/main/resources/db/migration`, named
  `V<yyyyMMddHHmm>__<what>.sql`. Never edit one that is on `main`: Flyway checks the checksums.
- Money (ADR-036): move it only through `Ledger.change`, which locks the people whose money moves before a balance is checked.
- Held money (ADR-050, `HeldPayments.kt` in `common/`): a hold begins and ends in one transaction with what it pays for. Lock the
  money first, then the order, then the listing, then the parcel. Whoever closes an account or deletes a user asks `UnsettledMoney`.
- Delivery (ADR-051): `server/delivery` only simulates it and has no routes; the marketplace knows `DeliveryService` and
  `ParcelListener` in `common/`. Parcels know no people. `PLAZA_DELIVERY_STEP_SECONDS` is their speed.
- Paying for subscriptions (ADR-052): `CardCharges` reads what is due from `charge_at`. Lock the money first, then the subscription; the row in
  `subscriptions_charge` is written in the transaction that moves the money.
- Tickets (ADR-056): plans are in the code (`Plans`), and one that was released never changes under its id. Lock the money first, then the events
  (all in one call), then the order. A train or a showing on a day is made by the first search for it. Halls are in `Plans` too, films in a migration. `SeatNews` knows in memory who looks at which seats;
  `PLAZA_TICKETS_STEP_SECONDS` is the speed of the simulated passengers, who stand still in tests.
- Savings (ADR-055): `InterestPayments` counts a month from the ledger with `SavingsInterest` from `contract`. `Ledger` shows other people
  only current accounts. Test accounts for a developer's database: `TestAccounts.kt` among the tests of `app`.
- Loans (ADR-055): `LoanChanges` locks the money first, and with it everything about the owner's loans. The debt is minus the balance of
  an account of the kind `loan`, which `AccountsRecords` leaves out everywhere but in `findLoanAccount`. The schedule is counted from the first
  day by `LoanSchedule` in `contract`, never stored; `check_at` says when the bank looks at a loan next. Whoever closes an account or
  deletes a user asks `OpenLoans`. The bank's day is `bankDay()`. A test moves the time with `MovableClock`.
- Split (ADR-053): every change locks the group, and every changed row takes the group's next version. A deleted row stays as a
  mark. A bank payment behind an expense is told only to whoever made it. A member is a name; an accepted invitation or a QR code links an account to it.
- JDBC blocks: a store runs its transactions with `Database.inTransaction` (`common/`), on the IO dispatcher. Text a person typed is
  searched with `column hasText word`.
- Work that comes round again: `repeatEvery(period, logger, failure) { }`. A limit for one person: `limitPerPerson`.
- Tests that touch the database use a real PostgreSQL (Testcontainers), so Docker must run. Keep the image version
  equal to `compose.yaml`.
