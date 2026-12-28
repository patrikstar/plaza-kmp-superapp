# ADR-027: One app database, and Split on Room

- **Status:** Accepted
- **Date:** 2026-12-20
- **Amended by:** [ADR-047](ADR-047-accounts-transfers-and-money-in-chat.md): a schema change is a new version with a migration;
  [ADR-053](ADR-053-split-sync-and-invitations.md): my member has an id of its own instead of `me`
- **Amends:** [ADR-026](ADR-026-budget-and-room-database.md) (one database file instead of one per mini-app; the
  `@Database` class moves out of the feature), [ADR-004](ADR-004-module-map.md) Amendment 2 (what a feature
  `database` module holds)
- **Refines:** [ADR-024](ADR-024-lock-free-in-memory-state.md) (Split's repository is no longer in memory),
  [ADR-020](ADR-020-split-groups-members-balances.md) (how groups, members and settlements are stored)

## Context
M2 moves Split from memory to the device: groups, expenses and settlements must survive a restart. While Split was in
memory its ids were generated per run, so Budget could import the same Split expense twice after a restart
(ADR-026, Consequences). Budget already has its own Room database file.

### One file or one per mini-app
1. **One `plaza.db` with every mini-app's tables** — chosen. One file, one connection pool and one place to open the
   database; transactions and joins across mini-apps are possible when needed (Budget's imported Split expenses).
   The price: one schema version for all mini-apps, so a change in one bumps it for every one, and the `@Database`
   class must list every feature's entities, so it can't live in a feature.
2. One file per mini-app (ADR-026) — each mini-app changes its schema alone, but no transaction spans two of them,
   and every mini-app repeats the opening code.

### Ids
1. **Random UUIDs made by the client** (`kotlin.uuid.Uuid`) — chosen. Made offline, unique without asking anyone,
   stable across restarts, and the server (M6) can keep them, so sync needs no id mapping.
2. Auto-increment numbers — simpler, but they collide with the server's ids and need remapping on sync.

### Storing a split
1. **Normalized tables** — chosen: `split_group`, `split_member`, `split_expense`, `split_expense_participant`,
   `split_settlement`. A participant row carries one value whose meaning depends on the expense's `split_kind`
   (`equal` / `exact` / `shares` / `percent`). Foreign keys keep payers and settlements inside their group.
2. The split serialized into one column — fewer tables, but no foreign keys and no queries on participants.

### Migrations
The app is in development and has no users to keep data for. Migrations start with the first release; until then the
version stays 1. A Room `MigrationTestHelper` test was considered: its Android build needs instrumentation (a device),
and host tests get the Android build, so the schema is checked by a plain host test instead.

## Decision
- **`app:database`** holds `@Database PlazaDatabase` (`plaza.db`, version 1, schema exported to `app/database/schemas/`
  and committed), its Koin module (`PlazaDatabase`, `DatabaseTransactions`, every feature's DAO) and
  `inMemoryPlazaDatabase(driver)` for data-layer tests. Room's processor runs only here and generates the DAOs of all
  features. Only `app:graph` depends on it in production; feature `data` modules use it in tests only.
- **Feature `database` modules** keep their entities, relations and DAOs, no `@Database` and no Room processor. Table
  names start with the feature's name (`budget_category`, `split_expense`). Budget's tables moved into `plaza.db`;
  `budget.db` is no longer opened.
- **`core:database`** gets `DatabaseTransactions.write { }`: an `IMMEDIATE` transaction that the DAO calls inside it
  join. A repository sees only its DAO and this interface, never the database class.
- **`feature:split:database`**: the five tables above. Members are keyed by
  `(group_id, id)`: the current user has the same id in every group. Lists are ordered by a `position` column (higher is
  newer for groups, expenses and settlements; join order for members and participants). Amounts are minor units in
  the group's currency, stored with the group. The balance is never stored: it is computed from expenses and
  settlements on every read, like before, so it can't drift.
- **`RoomGroupRepository`** replaces `InMemoryGroupRepository`. Every write reads the group, builds the changed
  `GroupDetails` (its `init` checks the change, as before) and writes only what changed, all in one
  `DatabaseTransactions.write`: no lock, no compare-and-set, and a failed check writes nothing. Reads are Room Flows
  with `distinctUntilChanged`. Split starts empty: the demo groups were removed on 2026-12-22, when accounts became real
  (ADR-035).
- **Tests**: repository tests run on the real database in memory (bundled SQLite on the JVM), including concurrent
  writes from real threads, every split kind round-tripping, and a second repository on the same database standing in
  for a restart. `PlazaDatabaseSchemaTest` creates the database on a file and checks the tables, that foreign keys are
  on, and that the created schema's identity hash equals the committed JSON.

## Consequences
- Split's data and ids survive a restart, so Budget's "already imported" check keeps working after one (ADR-026's
  known limitation is gone).
- Until version 2 (ADR-047) a schema change kept version 1, regenerated `schemas/…/1.json` in the same commit, and
  needed the app's data cleared on a device (Clear data or reinstall). There is deliberately no destructive fallback:
  a release must never wipe data silently.
- Data a user had in `budget.db` stays in that file and is no longer shown (development builds only).
- A feature with tables adds them to `PlazaDatabase`'s `entities` and its DAO to `plazaDatabaseModule`.
- Room's processor reads entities from other modules. That works for Android (checked); the iOS targets are not
  built while iOS builds are paused (Android-first) and are checked when SwiftUI work resumes.
