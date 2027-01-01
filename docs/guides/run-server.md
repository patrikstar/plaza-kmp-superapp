# Run the server locally

The server is one JVM process. What it needs, PostgreSQL and a mailbox for development, runs in Docker, so nothing
else is installed on the machine. It's free and works offline once the images are downloaded; only
exchange rates come from the internet.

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
| `localhost:1025` | Mailpit's SMTP port, where the server sends emails |

## Try the API

A new server has no accounts.

1. **Register.** Any address works, it needn't exist. The answer has a `challengeId`:
   ```sh
   curl -s localhost:8080/v1/auth/sign-up -H 'Content-Type: application/json' -d '{"firstName":"Olena","lastName":"Koval","birthDate":"1990-12-31","country":"UA","phone":"+380501234567","email":"olena@example.com","password":"olena-olena"}'
   ```
   The next time, the same with `sign-in` instead of `sign-up`, and with only the email and password.
2. **Get the code** from the email at <http://localhost:8025>.
3. **Send the code**, with your `challengeId` in the address. The answer has an `accessToken`:
   ```sh
   curl -s localhost:8080/v1/auth/challenges/CHALLENGE_ID/verify -H 'Content-Type: application/json' -d '{"code":"123456","deviceName":"Terminal"}'
   ```
4. **Ask who you are:**
   ```sh
   curl -s localhost:8080/v1/profile -H 'Authorization: Bearer ACCESS_TOKEN'
   ```

An error answer has a `traceId`; the same id is in the server's log lines of that request.

## Sign in from the app

The debug app looks for the server at `localhost:8080`, but on a phone or emulator `localhost` is the device itself.
`adb` can lead it to your machine:

1. **Connect the port.** Again after every reconnect or emulator restart:
   ```sh
   adb reverse tcp:8080 tcp:8080
   ```
2. **Open the app** and tap "Sign up". Any address works: every email of the local server ends up in Mailpit.
3. **Type the code** from the email at <http://localhost:8025>.

**Two people:** start a second emulator, connect its port too (`adb -s emulator-5556 reverse tcp:8080 tcp:8080`; `adb devices`
lists the names) and register another account there. In Chat, tap "New chat" and add the other one by email.

After that the app works without the server. "Something went wrong" on sign-in means that it can't reach it: check
<http://localhost:8080/health>, then step 1. Another address: `plaza.serverUrl` in `gradle.properties`.

An app installed before this had an older database: if it crashes at the start, clear its data
(`adb shell pm clear io.github.patrikstar.plaza`).

## Accounts to test with

One command empties the local database and fills it with people in different situations (ADR-055). **Everything in it is
deleted.** Stop the server first; PostgreSQL has to run.

```sh
./gradlew :server:app:seedTestAccounts
```

The password of all of them is `correct horse`; codes arrive in Mailpit as always.

| Email | What it has |
|---|---|
| `new@example.com` | Just signed up, identity not checked |
| `simple@example.com` | One account in UAH with a card: for opening and applying |
| `saver@example.com` | UAH, EUR and USD accounts with cards, savings in UAH and EUR with six months of interest |
| `borrower@example.com` | A loan on schedule, 5 of 12 payments made, and one repaid early before it |
| `overdue@example.com` | A loan with two missed payments. The money that is missing is on savings: move it, then pay |
| `lastpayment@example.com` | A loan whose last payment is tomorrow |
| `offer@example.com` | Asked for 100 000 UAH; the bank offers less and waits for an answer, for 7 days |

The months are counted back from today, and the interest and the payments of loans come from the server itself, not written by hand.
It takes about a minute. An app that was
signed in before has to sign in again.

## Good to know

- **Look into the database:** `docker compose exec postgres psql -U plaza` (`\dt` lists tables, `\q` leaves).
- **Start from an empty database:** `docker compose down -v` deletes the data.
- **"Connection to localhost:5432 refused"**: PostgreSQL isn't running, see step 1.
- **"Address already in use"**: another server is still running on 8080. Stop it, or pick another port:
  `PLAZA_PORT=8081 ./gradlew :server:app:run`.
- **Settings** are environment variables: `PLAZA_HOST`, `PLAZA_PORT`, `PLAZA_DB_URL`, `PLAZA_DB_USER`,
  `PLAZA_DB_PASSWORD`, `PLAZA_SMTP_HOST`, `PLAZA_SMTP_PORT`, `PLAZA_SMTP_USER`, `PLAZA_SMTP_PASSWORD`,
  `PLAZA_MAIL_FROM`, `PLAZA_TOKEN_SECRET`, `PLAZA_RATES_URL`, `PLAZA_DELIVERY_STEP_SECONDS` (how fast parcels move), `PLAZA_TICKETS_STEP_SECONDS`
  (how often a simulated passenger takes a seat). Unset ones use the local setup above; without a token secret the server makes one up at every start.
- **Tests** (`./gradlew :server:app:check`) need Docker too, but not `docker compose up`: they start a PostgreSQL
  and a mailbox of their own and remove them afterwards.
