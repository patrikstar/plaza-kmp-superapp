# ADR-009: Error handling & error codes

- **Status:** Accepted (catalog is living — extended per feature; amended: `Outcome<T>` + `AppError`, network mapping (Amendment 2), errors shown
  as overlays, see "Amendment 1")
- **Date:** 2026-12-09

## Context
Errors travel server → contract → data → presentation → UI on three UIs. The app will support **runtime language switching**, so server-provided human-readable messages cannot be shown to users. Errors must be identified by stable, machine-readable **codes**; text is resolved on the client from the current locale.

## Decision
### Error code
- A code is a **stable, namespaced, lowercase string**: `<feature>.<area>.<reason>`, e.g. `split.expense.shares_mismatch`.
  - Self-describing in logs/analytics, no numeric registry needed, no collisions between modules.
  - A code, once released, is **never renamed or reused** (it is part of the public API, old app versions depend on it).
- Codes are owned **per feature**: common codes in `shared/contract`, feature codes in the feature's contract module (ADR-004).
- Client-only codes (network conditions) are defined in `core:common` and are never sent by the server.

### Wire format (server → client)
RFC 9457 Problem Details with extensions:
```json
{
  "type": "https://plaza.local/errors/split.expense.shares_mismatch",
  "title": "Shares do not add up to the total",
  "status": 422,
  "code": "split.expense.shares_mismatch",
  "params": { "expectedMinor": 10000, "actualMinor": 9900 },
  "fieldErrors": [ { "field": "amount", "code": "validation.out_of_range", "params": { "min": 1 } } ],
  "traceId": "…"
}
```
- `title`/`detail` are for developers and logs only — never shown to users.
- `params` allow localized messages with arguments.
- `traceId` links client reports to server logs.

### Client handling
- Data layer maps exceptions and Problem Details to typed `DataError` carrying the `code` (+ params / field errors).
- Unknown codes (newer server, older app) parse into `Unknown(rawCode)` and fall back by HTTP status → generic message. **No exhaustive matching on wire codes without a fallback.**
- Repositories return an in-house `Outcome<T, E>` (not `kotlin.Result`: untyped error, value class exports poorly to Obj-C/Swift, `runCatching` swallows `CancellationException`). The helper always rethrows `CancellationException`. Arrow rejected as too heavy for the need.
- Presentation maps codes to `UiMessage` (string resource key + args + optional action such as Retry). Errors live in `UiState` (ADR-006). Text is resolved at render time → follows runtime language changes automatically.
- Global handling: 401 → token refresh; refresh failure / `auth.session.*` → `SessionManager` → `navigator.replaceAll(Login)`. `common.client.unsupported_version` → force-update screen.

## Initial catalog
### Common (`shared/contract`)
| Code | HTTP | Meaning |
|---|---|---|
| `common.unknown` | 500 | Unexpected error |
| `common.server.unavailable` | 503 | Maintenance / overload |
| `common.request.malformed` | 400, 405, 415 | The request can't be read (ADR-033) |
| `common.request.validation_failed` | 422 | See `fieldErrors` |
| `common.request.rate_limited` | 429 | Too many requests |
| `common.resource.not_found` | 404 | Generic not found |
| `common.resource.version_conflict` | 409 | Optimistic lock: data changed elsewhere |
| `common.idempotency.key_reused` | 422 | Same idempotency key, different payload |
| `common.client.unsupported_version` | 426 | App version too old → force update |

### Field validation (inside `fieldErrors`)
`validation.required`, `validation.too_short`, `validation.too_long`, `validation.out_of_range`, `validation.invalid_format`, `validation.duplicate`

### Client-only (`core:common`)
`client.network.no_connection`, `client.network.timeout`, `client.network.tls_failure`, `client.response.malformed`

### Auth (`feature/auth`)
| Code | HTTP | Meaning |
|---|---|---|
| `auth.credentials.invalid` | 401; 403 at account deletion | Wrong email or password, not saying which (ADR-021) |
| `auth.otp.invalid` | 400 | Wrong code |
| `auth.otp.expired` | 400 | Code expired |
| `auth.otp.too_many_attempts` | 429 | Locked for a period |
| `auth.otp.resend_too_soon` | 429 | Resend cooldown |
| `auth.password_reset.expired` | 400 | The permission to set a new password was used, is too old or unknown (ADR-043) |
| `auth.session.expired` | 401 | Refresh token expired |
| `auth.session.revoked` | 401 | The session was ended, or its account deleted (ADR-033) |
| `auth.token.invalid` | 401 | Missing, invalid or expired access token; not a refresh token |

### Split (`feature/split`)
| Code | HTTP | Meaning |
|---|---|---|
| `split.group.not_found` | 404 | Group does not exist / deleted |
| `split.group.not_member` | 403 | User is not a member |
| `split.expense.amount_invalid` | 422 | Amount ≤ 0 or exceeds limit |
| `split.expense.currency_unsupported` | 422 | Unknown ISO 4217 code |
| `split.expense.shares_mismatch` | 422 | Shares don't sum to total |
| `split.expense.payer_not_member` | 422 | Payer not in group |
| `split.settlement.exceeds_debt` | 422 | Settle-up larger than debt |
| `split.member.is_me` | 422 | Removing yourself (leaving is a separate action) |

## Amendment 1 (2026-12-14): `Outcome<T>` with `AppError`, errors shown as overlays
"Client handling" planned `Outcome<T, E>` with a typed error per repository and errors in `UiState`. Changed with
the first operation that can fail (saving an expense) and the overlay layer of ADR-017:
- **One error type.** `Outcome<out T>` is `Success(value)` or `Failure(error: AppError)`;
  `AppError(code, cause)` implements `CodedError` (`core:common`). A per-repository `E` would make every caller
  write the same mapping to a dialog; the code already says what happened, and `cause` keeps the original for logs.
  Field errors and params will extend `AppError` when the server sends them (`DataError` of "Client handling").
- **`outcomeOf { }`** builds one: an `Exception` becomes `Failure(AppError.from(it))` — a `CodedError` keeps its
  code, anything else is `common.unknown` — and `CancellationException` is rethrown. Helpers: `map`, `flatMap`,
  `onSuccess`, `onError`, `getOrNull`. Not `kotlin.Result` (reasons above).
- **Repositories and use cases return `Outcome` for operations that can fail** (`GroupRepository.addExpense`).
  Observed streams (`Flow`) keep failing as flows; the ViewModel turns that into a dialog (ADR-017 Amendment 1).
- **Errors are shown through the ViewModel's `overlays`, not `UiState`** (supersedes "Errors live in `UiState`"):
  `outcome.onError(::showError)` maps the code to a dialog (`client.network.no_connection` → no internet, anything
  else → general). Field validation errors stay in `UiState` (they belong to a field, e.g. `TitleError`).
- Until `shared/contract` exists, `CommonErrorCodes` (`common.unknown`, `common.resource.not_found`) live in
  `core:common` next to `ClientErrorCodes`; they move to the contract with the same values.

## Amendment 2 (2026-12-19): network failures on the client
`core:network`'s `networkCall { }` maps HTTP and I/O failures to codes: timeouts, TLS, 404, 429, 5xx, malformed
bodies, no connection (table in [ADR-023](ADR-023-exchange-rates-and-network-client.md)). `CommonErrorCodes` gains
`common.server.unavailable` and `common.request.rate_limited` (same values as the catalog above).
`Outcome.getOrThrow()` throws an `AppErrorException` that keeps the code, for flows built from one-shot calls.

## Amendment 3 (2026-12-22): "no connection" means no internet
`client.network.no_connection` used to stand for any I/O failure, so a server that was down told people to check their
internet. Now it is only for a device without internet; a server that refuses the connection or drops it is
`common.server.unavailable`, like HTTP 5xx, and shows the general error. The failed call itself tells which one it is, so
the app needs no connectivity permission. The price: a connection lost in the middle of a call shows the general error
once, and the next try says that there is no internet.

## Consequences
- Language switching works without server round-trips.
- Catalog grows with features; each feature owns and documents its codes.
- Server and client share code constants via contract modules → typos are compile errors.
