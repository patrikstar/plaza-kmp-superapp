# core/network

Ktor HTTP client (ADR-023), used only by `data` modules.
- Our server: ask for `ServerClient` (bound by Auth's data module): it adds the access token and refreshes it (ADR-034).
  Third-party APIs: `HttpClient`, which never sees the token.
- One engine and one `HttpClient` per app (`networkModule`): OkHttp on Android, Darwin on iOS; JSON ignores unknown keys;
  `expectSuccess = true`. Tests build one with `plazaHttpClient(MockEngine { … })`.
- Wrap every call in `networkCall { }`: it returns `Outcome` with an ADR-009 code and rethrows cancellation. New
  status or exception mappings go in `networkErrorCode()` with a test in `NetworkCallTest`.
- An error of our server keeps its `code` (Problem Details); anything else goes by the status.
- A copy of the server's data that follows it: `followServer(server::listen, refresh = ::refresh)` in the repository,
  `LiveConnection.listenFor(<Feature>Signal.CHANGED)` in its server class, `CurrentUser.whileSignedIn { }` in its background work.
- DTOs of our server live in `feature/<f>/contract`, of a third party in the feature's `data` module (`@Serializable`, `kotlin.serialization` plugin there); keep decimals as
  `JsonPrimitive` text, never `Double`, when they are money or rates.
