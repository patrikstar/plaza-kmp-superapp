# shared/kernel

Pure money rules shared with the future Ktor server (ADR-002). Targets: android, ios, jvm.
- stdlib only: no coroutines, IO, serialization, platform code. Deterministic on every target.
- Money = `Long` minor units + ISO 4217 `Currency`; never floating point; overflow-checked math.
- Kernel types never appear in API DTOs (ADR-003).
- Every rule gets unit tests (`:shared:kernel:jvmTest`).
