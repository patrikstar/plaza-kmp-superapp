# core/presentation

`MviViewModel<State, Intent, Effect>` (ADR-005, ADR-017), `MoneyFormatter` (expect/actual), `AmountParser`.
- `AmountParser.parse(…, maxMinor)` for a field with a maximum, `parseBound` for an end of a range; `clockTime` for "14:05".
- Pure Kotlin, exported to Swift: no Compose types, no UI copy; plain types and sealed interfaces.
- State: `reduce { copy(...) }`. Effects: transient UI only, `emit` never drops; navigation is never an effect.
- Screen content: `observeScreenContent(onBack) { }` — failed load → blocking `LoadFailed` (Retry / Back),
  `showNotFound()` → blocking `NotFound`; the UI calls `onDialogAction` (ADR-017 Amendment 1). A root screen
  (`onBack = null`) gets `overlays.contentError` instead, shown inline; its Retry is `onContentRetry()` (Amendment 2).
- Blocking work: `launchWithLoading { }`; a failed `Outcome` → `.onError(::showError)` (dialog by code).
  Other flows: `collectInViewModelScope`.
- Always rethrow `CancellationException`.
- Changes to the base class affect every screen on three clients: keep tests in `MviViewModelTest` green.
