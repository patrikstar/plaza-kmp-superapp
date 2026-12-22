# shared/kernel

Pure money rules shared with the future Ktor server (ADR-002). Targets: android, ios, jvm.
- stdlib only: no coroutines, IO, serialization, platform code. Deterministic on every target.
- Money = `Long` minor units + ISO 4217 `Currency`; never floating point; overflow-checked math.
- `ExchangeRate` = decimal (`unscaled` × 10^−`scale`) parsed from text; `convert` rounds half to even (ADR-023).
- `Iban` and `CardNumber` check their check digits; what they are used for stays in the features (ADR-036).
- Kernel types never appear in API DTOs (ADR-003).
- Every rule gets unit tests (`:shared:kernel:jvmTest`).
