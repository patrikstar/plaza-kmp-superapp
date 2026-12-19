# core/database

Room 3 plumbing for feature `database` modules (ADR-026); no schema of its own.
- A feature's schema lives in `feature/<f>/database` (entities, DAOs, `@Database`), seen only by its `data` module and
  the assemblers (Konsist). The module applies the `ksp` and `room` plugins and exports the schema to `schemas/`.
- Open a database with `directory.databaseBuilder(fileName) { … }.buildPlazaDatabase()`, bound as a Koin `single`.
- `DatabaseDirectory` comes from each assembler: Android's `databases` folder, `iosDatabaseDirectory()` on iOS.
- Drivers: `AndroidSQLiteDriver` on Android, `BundledSQLiteDriver` on iOS; tests use the bundled driver with an
  in-memory database.
- A schema change bumps the version, adds a migration and a test against the exported JSON.
