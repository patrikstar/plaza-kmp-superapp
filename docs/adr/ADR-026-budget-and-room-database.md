# ADR-026: Budget mini-app and the Room database

- **Status:** Accepted (amended by [ADR-027](ADR-027-one-app-database-and-split-on-room.md): one `plaza.db` for
  all mini-apps, the `@Database` class in `app:database`)
- **Date:** 2026-12-19
- **Refines:** [ADR-004](ADR-004-module-map.md) (`core:database`, feature `database` modules, `split:api`,
  `rates:api`), [ADR-010](ADR-010-design-system.md) (chart colors), [ADR-022](ADR-022-super-app-home-and-mini-app-registry.md)
  (a third mini-app, a mini-app opening another one)
- **Amended by:** [ADR-054](ADR-054-bank-payments-in-split.md): the same money can come from the bank and from Split; the second import
  doesn't select it by itself
- **Pulls forward from M2:** the local database decision ("Room KMP vs SQLDelight", ROADMAP) and `core:database`.

## Context
The third mini-app is a personal budget: categories with monthly limits, expenses, and a month screen with a donut
chart. Unlike Split and Exchange rates it is useless without persistence: a budget that forgets the month on restart
shows nothing. So it brings the database that M2 planned for later. It also shows two mini-apps working together:
my shares of Split's expenses can be moved into the budget, from either app.

### Database
1. **Room KMP (Room 3, `androidx.room3`)** — chosen. Annotated entities and DAOs, Flow queries that re-emit on
   change, schema export with migration tests, the same library Android developers already know; Kotlin-first since
   Room 3 (KSP only, coroutines only, `SQLiteDriver`). Its generated code needs `expect object` constructors (Beta
   expect/actual classes: one compiler flag in the database module).
2. SQLDelight — SQL files first, generated Kotlin, mature on iOS. Equally good; Room was picked because it is what
   Android teams use and what a recruiter expects to see next to Compose.
3. DataStore — one document, no queries by month; fine for settings (ADR-025), not for a ledger.

Room 3.0.3 (stable; 3.1 is a release candidate), `androidx.sqlite` 2.7.1, KSP 2.3.16, kotlinx-datetime 0.9.0 for
`LocalDate`/`YearMonth` (checked 2026-12-19).

### Drivers
1. **`AndroidSQLiteDriver` on Android, `BundledSQLiteDriver` on iOS** — chosen. Android uses the system SQLite (no
   native library in the APK); iOS bundles one SQLite build, the same everywhere.
2. `BundledSQLiteDriver` everywhere — one SQLite version, but a native library per ABI in the APK.

Android host tests use the bundled driver (`sqlite-bundled-jvm`) with Room's in-memory builder: real SQL on the JVM,
no emulator, no Robolectric.

### Chart
1. **Own donut on Compose Canvas** — chosen. A ring of arcs over a muted track, animated with the design system's
   motion tokens, one `contentDescription` for screen readers (the category list carries the same numbers).
2. A chart library (Vico, KoalaPlot) — more chart types than one donut needs, and less to show.

### Split → Budget
1. **Split exposes a read-only `SplitExpensesSource` in `feature:split:api`; Budget imports from it** — chosen.
   Budget depends on Split's public surface only (ADR-004), Split knows nothing of Budget.
2. Budget reads Split's domain — breaks the feature boundary.
3. Split pushes expenses into Budget — Split would depend on Budget.

## Decision
- **`core:database`** (helpers, no schema): `DatabaseDirectory` (bound by each assembler: Android's `databases`
  folder, `Application Support/databases` on iOS), `DatabaseDirectory.databaseBuilder(fileName, factory)`,
  `platformSQLiteDriver()` and `buildPlazaDatabase()` (driver + `Dispatchers.IO` for queries). It exposes Room as
  `api`, so a feature database module only adds the KSP and Room plugins.
- **`feature:budget:database`**: entities, `BudgetDao`, `@Database BudgetDatabase` (version 1, schema exported to
  `schemas/`, checked into git: the base of future migration tests). A Konsist rule keeps database modules
  depending only on `core:database`, and only a feature's `data` and the assemblers may import a database.
- **Storage model**: money as minor units plus the budget's currency, which is fixed when the budget is created (the
  Settings default currency at the first open); dates as epoch days; preset categories stored by a stable key and
  named by the UI (English and Ukrainian), custom categories by their name; a category's chart color is an index
  `0..7`. A category with expenses can't be deleted (foreign key `RESTRICT`); there is no category delete in v1.
- **`feature/budget`** as a mini-app (tile order 30, `BudgetRoute.Month` first): `domain` (models, month summary,
  `ImportSplitExpenses`), `data` (`RoomBudgetRepository`), `presentation` (six ViewModels), `ui` (Compose).
- **Import from Split**: my share of each picked expense, in one chosen category, dated today. A share in another
  currency is converted at today's rate through `feature:rates:api`'s `ExchangeRateSource` (half-even rounding);
  a share that rounds to zero is skipped. An imported expense remembers `(groupId, expenseId)`; a unique index
  makes importing it twice a no-op, and the screen shows it as already in the budget.
- **Split's "Move my shares to Budget"** on group details calls `MoveExpensesToBudget`, implemented by the app graph
  (Split knows no other feature, like `OpenSettings` for Home). It opens `BudgetRoute.ImportFromSplit` on top of the
  group, so Back returns to Split.
- **Design system**: eight `color.chart.series1..8` tokens (each ≥ 3:1 against `surface.default`, checked by the
  token build); `PlazaScreenScaffold` gets a snackbar host ("3 expenses moved"); `PlazaSheetHeader`'s confirm action
  is optional (a picker sheet acts on tap).

## Consequences
- Split itself is still in memory with generated ids: after a restart its expenses get new ids, so an expense
  imported before the restart can be imported again. Goes away when Split moves to the database (M2).
- The rate used for a conversion isn't stored with the expense; the budget keeps only the converted amount.
- Changing the default currency later doesn't touch an existing budget (it would need to convert every amount).
- No migration yet: version 1. The first schema change adds a migration and a test against `schemas/1.json`.
- SwiftUI got the Budget screens in the SwiftUI catch-up (2026-12-24). There the donut is a `SectorMark` of Swift Charts,
  the system's own framework, instead of a drawing on a canvas; the category is a menu in the form instead of chips. The iOS-Compose app shows Budget through the shared UI (not run while iOS builds are paused).
