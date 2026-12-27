# core/designsystem

Compose theme, tokens and shared components (ADR-010, ADR-017).
- Screens use semantic tokens only. Tokens are generated from `design/tokens` — never edit generated code.
- Every component has a SwiftUI twin in `iosApp/Packages/PlazaDesignSystem` with the same name, and appears in
  both catalogs (`app/catalog`, `CatalogView`).
- Components: `PlazaScreenScaffold`, `PlazaListRow`, `LabeledAmount`, `StateMessage` (a whole screen is empty), `SectionMessage` (one section is), skeletons, `PlazaTextField`,
  `PlazaPasswordField`, `PlazaCodeField`, `PlazaSearchField` (no SwiftUI twins yet: SwiftUI catch-up),
  `MiniAppShortcut` + `MiniAppAppearance` (main screen, ADR-041) and `CountBadge` (ADR-031; no SwiftUI twins yet),
  `PlazaTint` + `TintTile`, `PlazaFilterChip` (never Material's `FilterChip`) in a `PlazaChipRow` that wraps, `PlazaRowGroup` + `PlazaGroupedRow` (ADR-010 Amendment 1;
  no SwiftUI twins yet), `PlazaDateField` (opens a date picker),
  `PlazaCountryField` + `PlazaPhoneField` (ADR-044; no SwiftUI twins yet), `PlazaMark` and `SettingsButton` (ADR-040; no SwiftUI twins yet),
  `PlazaOptionRow` (one of several, with a radio button; SwiftUI has its own `Picker`), `PlazaCaption`, `PlazaLabeledText`
  (no SwiftUI twins yet), `LoadErrorMessage` (a part of a list didn't load; SwiftUI: `LoadErrorView`),
  `PlazaSheetHeader` (confirm action optional, "Cancel" by default), `ScreenOverlays`, `ContentErrorMessage` (root screen's failed load),
  `ObserveEffects` (the only way to collect effects).
- Sheets and dialogs are windows above the app lock (ADR-042). Open them only with `PlazaModalSheet`, `PlazaDatePickerDialog` or
  `ScreenOverlays`' dialogs, which know `LocalScreensGuard`; a new text field reports typing to it (`reportingTyping`).
- A sheet that is a part of its screen's state closes with `rememberHideThen(sheet)`; Material's date pickers get days through
  `epochDayToPickerMillis` / `pickerMillisToEpochDay`.
- `PlazaStrings`: copy shared by every mini-app (amount input errors, month in a date, a long date, countries, Retry). Don't copy these into
  a feature's strings.
- Main actions go into `PlazaScreenScaffold(actionBar = …)`, not into a floating button.
- App bar: `PlazaScreenScaffold(appBar = …)`, a `PlazaAppBar` (ADR-017 Amendment 5). Banking: `Personal` on the main screen, `Centered`
  with `PlazaRoundButton`s inside; the other mini-apps `Compact`, later a bar in their tint.
- `PlazaScreenScaffold` takes a `SnackbarHostState` for a screen that confirms an action with a snackbar.
- Charts use `chartSeries1..8` (≥ 3:1 on `surface.default`); a feature draws its own chart (Budget's donut, ADR-026).
- Amounts: tabular figures, explicit `+`/`−`, accessibility label; never color alone. Previews for each state.
