# ADR-032: Server foundation

- **Status:** Accepted
- **Date:** 2026-12-21
- **Refines:** [ADR-001](ADR-001-product-scope.md) (own Ktor server, PostgreSQL in Docker),
  [ADR-004](ADR-004-module-map.md) (`server/*`), [ADR-007](ADR-007-dependency-injection.md) (Koin on the server)

## Context
M6 starts the backend: accounts and sign-in first, then the mini-apps' data. ADR-001 and ADR-004 already chose a Ktor
modular monolith in this repository. Open were: where it runs, how it reads settings, and how it talks to the database.

### Where it runs
1. **On the developer's machine first, deployment as a later step** — chosen. Free, works offline, easy to debug.
2. In the cloud from the start — a recruiter could use it at once, but free plans put an idle server to sleep, and
   every change would need a deployment.

The code is the same in both places. Only settings differ (addresses, passwords), so they are the only thing outside it.

### Database access
1. **Exposed (JDBC) + Flyway** — chosen. Queries are typed Kotlin; the schema is plain SQL migrations.
2. jOOQ + Flyway — stronger for complex SQL, but its code is generated from a schema, one more build step.
3. Plain JDBC — no dependency, but every query maps its rows by hand.

## Decision
- **`server/app`** is the assembler: Netty, the Koin graph, settings, database. Features become modules next to it
  (`server/auth`, …): routes → service → repository. The convention plugin is `plaza.server`.
- **The server sees only `shared:kernel` and `contract` modules**, and apps never see the server (`ServerRulesTest`).
- **Settings are environment variables** (`PLAZA_*`) read once into `ServerConfig`. Defaults match `compose.yaml`, so a
  local run needs none. By default the server listens to this machine only; the container image opens it up.
- **`compose.yaml`** runs PostgreSQL 18 and Mailpit, a mailbox that shows the emails the server sends. The server itself
  runs from Gradle or Android Studio, so the debugger works. PostgreSQL 19 is out, but only as 19.0.
- **Migrations run at start**, before the first query. Each server module owns its SQL files; versions are timestamps,
  so two branches rarely pick the same one.
- **No database, no start.** A database lost later makes `GET /health` answer 503.
- **Tests use a real PostgreSQL** (Testcontainers), not an in-memory stand-in with a different SQL dialect.
- **`server/Dockerfile`** packs the distribution Gradle builds. CI builds the image, so deployment stays possible.

Versions (latest stable, checked 2026-12-21): Ktor 3.6.3 (the client's), Exposed 1.6.2, Flyway 13.15.0, HikariCP 7.1.0,
PostgreSQL JDBC 42.7.15, Logback 1.6.10, Testcontainers 2.0.5.

## Consequences
- Working on the server needs Docker; the apps still build and test without it.
- One server process migrates at start. Several at once are safe (Flyway takes a lock), but a migration must then keep
  the older version working.
- Nothing uses the server yet: contracts, accounts and sign-in come next.
