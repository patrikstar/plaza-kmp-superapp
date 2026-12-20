# core/common

Client-wide basics with no UI: `AppInfo` (provided by each assembler), `CodedError` / `ClientErrorCodes` /
`CommonErrorCodes` (ADR-009 codes: `<feature>.<area>.<reason>`, never renamed once released), `Outcome<T>` with
`AppError(code, cause)` built by `outcomeOf { }` (rethrows `CancellationException`), `SuspendUseCase`
(only for real logic; an operation that can fail returns `Outcome`). `Today`: the user's date, provided once by
`app:graph`.
`updateAndReturn { }` on `MutableStateFlow`: compare-and-set with a result, for lock-free state (ADR-024).
Keep it small: everything here reaches every module.
