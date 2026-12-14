# core/common

Client-wide basics with no UI: `AppInfo` (provided by each assembler), `CodedError` / `ClientErrorCodes`
(ADR-009 codes: `<feature>.<area>.<reason>`, never renamed once released), `SuspendUseCase` / `FlowUseCase`
(only for real logic, errors are part of the result). Keep it small: everything here reaches every module.
