# server/*

Ktor modular monolith (ADR-032), plain Kotlin/JVM (`plaza.server`). Run it: `docs/guides/run-server.md`.
- `app/`: assembler. `Main` starts Netty, `serverModule` is the Koin graph, `ServerConfig` reads `PLAZA_*` environment
  variables with defaults for `compose.yaml`. No settings anywhere else, no secrets in git.
- A feature is a module next to `app` (`server/auth` ↔ `feature/auth`): routes → service → repository.
- Sees only `shared:kernel` and `contract` modules, never client code (`ServerRulesTest`).
- Schema changes: a new SQL file in the owning module's `src/main/resources/db/migration`, named
  `V<yyyyMMddHHmm>__<what>.sql`. Never edit one that is on `main`: Flyway checks the checksums.
- JDBC blocks: run Exposed transactions in `withContext(Dispatchers.IO)`.
- Tests that touch the database use a real PostgreSQL (Testcontainers), so Docker must run. Keep the image version
  equal to `compose.yaml`.
