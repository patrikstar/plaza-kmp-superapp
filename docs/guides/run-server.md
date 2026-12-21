# Run the server locally

The server is one JVM process. What it needs, PostgreSQL and a mailbox for development, runs in Docker, so nothing
else is installed on the machine. It's free and works offline once the images are downloaded.

## Once: install Docker

On a Mac, [OrbStack](https://orbstack.dev) is a light way to run it (free for personal use); Docker Desktop works too.

```sh
brew install orbstack
```

Open OrbStack once and let it finish its setup, then check: `docker compose version` prints a version.

## Every time

1. **Start PostgreSQL and the mailbox.** `-d` leaves them running in the background.
   ```sh
   docker compose up -d
   ```
   `docker compose ps` should show `postgres` as `healthy`.
2. **Start the server**, in the terminal:
   ```sh
   ./gradlew :server:app:run
   ```
   or in Android Studio, with the debugger: open `server/app/…/Main.kt` and click the green arrow next to `main`.
   It creates and updates its tables by itself. Gradle stays at "EXECUTING": the server is running.
3. **Check it:** <http://localhost:8080/health> answers `{"status":"up"}`.

Stop the server with Ctrl+C (or the Stop button), the containers with `docker compose down`.

## What runs where

| Address | What |
|---|---|
| `localhost:8080` | the server |
| `localhost:5432` | PostgreSQL: database, user and password are all `plaza` |
| `localhost:8025` | Mailpit: every email the server sends, in the browser |
| `localhost:1025` | Mailpit's SMTP port, where the server will send emails |

## Good to know

- **Look into the database:** `docker compose exec postgres psql -U plaza` (`\dt` lists tables, `\q` leaves).
- **Start from an empty database:** `docker compose down -v` deletes the data.
- **"Connection to localhost:5432 refused"**: PostgreSQL isn't running, see step 1.
- **"Address already in use"**: another server is still running on 8080. Stop it, or pick another port:
  `PLAZA_PORT=8081 ./gradlew :server:app:run`.
- **Settings** are environment variables: `PLAZA_HOST`, `PLAZA_PORT`, `PLAZA_DB_URL`, `PLAZA_DB_USER`,
  `PLAZA_DB_PASSWORD`. Unset ones use the local setup above.
- **Tests** (`./gradlew :server:app:check`) need Docker too, but not `docker compose up`: they start a PostgreSQL of
  their own and remove it afterwards.
