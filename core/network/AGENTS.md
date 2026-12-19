# core/network

Ktor HTTP client (ADR-023), used only by `data` modules.
- One `HttpClient` per app (`networkModule`): OkHttp on Android, Darwin on iOS; JSON ignores unknown keys;
  `expectSuccess = true`. Tests build one with `plazaHttpClient(MockEngine { … })`.
- Wrap every call in `networkCall { }`: it returns `Outcome` with an ADR-009 code and rethrows cancellation. New
  status or exception mappings go in `networkErrorCode()` with a test in `NetworkCallTest`.
- DTOs live in the feature's `data` module (`@Serializable`, `kotlin.serialization` plugin there); keep decimals as
  `JsonPrimitive` text, never `Double`, when they are money or rates.
