# core/database

Room 3 plumbing for feature `database` modules (ADR-026); no schema of its own.
- One database for the app (ADR-027): `@Database PlazaDatabase` in `app/database` lists every feature's entities and
  runs Room's processor; its schema is exported to `app/database/schemas/`.
- A feature's tables live in `feature/<f>/database` (entities, relations, DAOs; tables prefixed with the feature),
  seen only by its `data` module and the assemblers (Konsist). No `ksp`/`room` plugins there.
- A read-modify-write runs in `DatabaseTransactions.write { }`; DAO calls inside it join the transaction.
- `DatabaseDirectory` comes from each assembler: Android's `databases` folder, `iosDatabaseDirectory()` on iOS.
- Drivers: `AndroidSQLiteDriver` on Android, `BundledSQLiteDriver` on iOS; data-layer tests use
  `inMemoryDatabase()` of `app:databaseTesting`, on the bundled driver.
- Until the first release the version stays 1: a schema change regenerates `1.json` in the same commit (the schema
  test fails otherwise) and needs the app's data cleared on a device. Migrations start with the first release.
