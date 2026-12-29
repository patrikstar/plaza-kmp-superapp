# ADR-023: Exchange rates mini-app and the first network client

- **Status:** Accepted
- **Date:** 2026-12-19
- **Amends:** [ADR-001](ADR-001-product-scope.md) (one external, read-only data API),
  [ADR-009](ADR-009-error-handling.md) (client-side mapping of network failures)
- **Refines:** [ADR-004](ADR-004-module-map.md) (`core:network`), [ADR-022](ADR-022-super-app-home-and-mini-app-registry.md)

## Context
The super app needs a second mini-app (ROADMAP M3), small and different from Split. Exchange rates was picked: it
brings the first HTTP client, real network failures and a cache, which Split (in memory) never had. The backend
(M6) doesn't exist yet, and ADR-001 promised "no third-party API keys, no external data APIs".

### Rate source
1. **Frankfurter** (`api.frankfurter.dev/v2`) — chosen. Free, no key, no quotas, open source and self-hostable;
   rates from central banks (ECB, NBU, …). A real REST API with query parameters and error responses (422 for an
   unknown currency), so the error mapping meets real cases.
2. fawazahmed0 `currency-api` on a CDN — no limits, crypto included, but static JSON files: little to show about
   errors.
3. Ktor `MockEngine` until our server exists — true to ADR-001, but no real network on a device.

### Cache
1. **In memory, per base currency, with a max age; stale data served after a failed refresh** — chosen, simple;
   the persistent database is M2.
2. A JSON file cache — would pull M2 work forward.

## Decision
### ADR-001 amendment
One external **read-only** data API is allowed for a mini-app whose data is public (exchange rates), as long as it
needs no key and the app still runs with one command. When the Ktor server exists (M6), it may proxy the source;
the client then switches base URL, not code.

### `core:network`
- Ktor **3.6.3** (OkHttp engine on Android, Darwin on iOS), kotlinx.serialization **1.13.0** (latest stable,
  checked 2026-12-19). One `HttpClient` per app (`networkModule`): JSON with `ignoreUnknownKeys`, connect timeout
  10 s, request timeout 20 s, `expectSuccess = true` so every non-2xx response is an exception.
- `networkCall { }` returns an `Outcome` and maps failures to ADR-009 codes; `CancellationException` is rethrown:

  | Failure | Code |
  |---|---|
  | request / connect / socket timeout | `client.network.timeout` |
  | TLS (`SSLException`; NSURLError −1200…−1206) | `client.network.tls_failure` |
  | HTTP 404 | `common.resource.not_found` |
  | HTTP 429 | `common.request.rate_limited` |
  | HTTP 5xx | `common.server.unavailable` |
  | other HTTP status | `common.unknown` |
  | body doesn't match the DTO | `client.response.malformed` |
  | no internet (`UnknownHostException`, `ENETUNREACH`; NSURLError −1009, −1018…−1020) | `client.network.no_connection` |
  | any other I/O error: the server doesn't answer | `common.server.unavailable` |

  Third-party APIs send no ADR-009 codes, so the HTTP status is all there is. Problem Details from our own server
  (M6) are parsed in the same place.
- The module declares the `INTERNET` permission in its Android manifest, so any app that uses it gets it.

### Money: `ExchangeRate` in `shared:kernel`
- A rate is a decimal: `unscaled: Long` × 10^−`scale`, parsed from the JSON number's text (`48.498`, `6.1E-5`),
  never through a `Double`. The DTO keeps the rate as a `JsonPrimitive` for that reason.
- `convert(money)` multiplies in minor units with overflow checks and rounds **half to even** to the target
  currency's minor unit (JPY has none). An overflow throws; the screen shows no result for that row.

### `feature/rates` (a mini-app, ADR-022)
- `domain`: `ExchangeRatesRepository.rates(base, forceRefresh): Outcome<RatesSnapshot>`, `RatesSnapshot(base,
  rates, refreshError)`, `RatesCurrencies` (15 common fiat currencies; Frankfurter's 200+ include crypto). Default base:
  EUR, until preferences (M2).
- `data`: `FrankfurterApi` (`GET /v2/rates?base=…&quotes=…`), `CachedExchangeRatesRepository`: max age 1 hour
  (central banks publish once a working day), measured with a monotonic `TimeSource`. Lock-free: an immutable map in a `MutableStateFlow`, written with
  `update` (compare-and-set); the network call runs outside it, so two simultaneous calls may both load (harmless).
  A failed load serves the last rates for that base with the `refreshError`, which makes them stale; it fails only when there is nothing cached.
- `presentation`: `RatesRoute.Rates` and `RatesRoute.PickBase` (a sheet). `RatesViewModel` loads through
  `observeScreenContent` (a failed first load is the blocking dialog with Retry / Back, ADR-017) and reloads when
  the base changes; pull to refresh skips the cache (ADR-017 Amendment 6). The typed amount is parsed with `AmountParser` and converted
  for every row; an empty field just hides the results. `SelectedBaseCurrency` (one per app) carries the choice
  from the picker to the screen. `Outcome.getOrThrow()` (`core:common`) turns a one-shot `Outcome` into a flow
  failure with the same code.
- `ui`: amount field + base currency button, one row per quote ("1 EUR = 48.498 UAH" and the converted amount),
  a note when the rates are stale, the source credited at the bottom.

### Clients
Android and iOS-Compose (shared Compose UI). SwiftUI got it in the catch-up (2026-12-24); its umbrella links
the new modules so the Koin graph check still passes.

## Consequences
- The app needs the network for one mini-app; everything else still works offline.
- The cache is gone after a restart: the first open offline shows the load-failure dialog. M2 can keep the last
  snapshot in the database.
- Rates are indicative (central bank reference rates), and the screen says so: no money moves (ADR-001).
