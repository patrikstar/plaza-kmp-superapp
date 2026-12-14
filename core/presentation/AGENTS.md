# core/presentation

`MviViewModel<State, Intent, Effect>` (ADR-005, ADR-017), `MoneyFormatter` (expect/actual), `AmountParser`.
- Pure Kotlin, exported to Swift: no Compose types, no UI copy; plain types and sealed interfaces.
- State: `reduce { copy(...) }`. Effects: transient UI only, `emit` never drops; navigation is never an effect.
- Blocking work: `launchWithLoading { }` (errors → `ScreenDialog` by code). Flows: `collectInViewModelScope`.
- Always rethrow `CancellationException`.
- Changes to the base class affect every screen on three clients: keep tests in `MviViewModelTest` green.
