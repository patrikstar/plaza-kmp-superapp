# ADR-010: Design system

- **Status:** Accepted (token values are a draft — tuned in the component catalog)
- **Date:** 2026-12-09

## Context
Three UIs (Android Compose, iOS Compose, iOS SwiftUI) must share one brand, while each keeps native platform behaviour. Tokens must be defined once.

## Decision
### Principle
**Shared brand, native behaviour.** Colors, type, spacing, radii, motion are identical everywhere; components follow platform conventions (HIG on SwiftUI, Material on Compose).

### Token tiers
`primitive` (raw palette) → `semantic` (meaning: surface, text, amount.positive…) → `component` (only where needed). Screens use **semantic tokens only**.

### Source of truth & generation
- Tokens are JSON in **W3C Design Tokens format (DTCG 2025.10, stable)** under `design/tokens/` (`palette.json`, `semantic.dark.json`, `semantic.light.json`, `typography.json`, `dimension.json`, `motion.json`).
- An in-house Gradle task in `build-logic` (`generateDesignTokens`, Kotlin, no Node/Style Dictionary) resolves aliases and generates:
  - **Kotlin/Compose** → `core/designsystem/compose` (build dir, runs before compilation);
  - **Swift + Asset Catalog** (light/dark colorsets) → `iosApp/Packages/PlazaDesignSystem` — **committed to git** so Xcode/SwiftUI Previews work without Gradle; CI verifies generated files are up to date.
- The generator also runs a **WCAG contrast lint** on declared text/background pairs (AA 4.5:1 for body text, 3:1 for large text/UI) — build fails on violations.
- No separate `tokens` module: only Compose consumes Kotlin tokens; presentation must not know colors.

### Generator implementation (step 6.2a)
- `build-logic/design-tokens`: pure Kotlin library (no Gradle API) — JSON reader, DTCG tree flattening (`$type` inheritance), alias resolver with cycle detection, validators (theme parity, WCAG contrast), Kotlin and Swift emitters; unit-tested.
- `build-logic/convention`: thin `plaza.design.tokens` plugin with a cacheable `generateDesignTokens` task.
- No KotlinPoet and no JSON library: generated code is a flat list of properties, and every build-logic dependency lands on the classpath of all build scripts. A ~150-line strict JSON reader is cheaper.
- Contrast rules live in `design/tokens/contrast.json` under `$extensions."io.github.patrikstar.plaza.contrast"` (DTCG vendor extension).
- Step 6.2b adds `typography.json` (DTCG `typography` composite; `$extensions` carry `iosTextStyle` for Dynamic Type and `tabularNumbers`, `fontFamily` token lists bundled faces), `dimension.json` (spacing, radius; `px` only — `rem` is rejected) and `motion.json` (`duration`, `cubicBezier`). Typography is emitted as data (`PlazaTextStyleToken`); the hand-written theme combines it with the bundled font. Swift output avoids storing `Font`/`Animation` in statics (Swift 6 `Sendable` rules).
- First run caught a real violation: light `status.warning` #B26B00 on white was 4.20:1 → changed to #A86500 (4.64:1).

### Platform mapping
- **Compose:** tokens mapped into `MaterialTheme` (ColorScheme, Typography, Shapes); extras (amount colors, spacing, motion) via `PlazaTheme` CompositionLocals. Plaza components are thin wrappers over Material 3. Material 3 Expressive evaluated later.
- **SwiftUI:** local Swift package `PlazaDesignSystem` — native components styled via `ButtonStyle`, `ViewModifier`, etc.; text styles use `Font.custom(_:size:relativeTo:)` for Dynamic Type.
- iOS-Compose target will look Material-like — an accepted, documented trade-off of shared UI (compared side by side with SwiftUI in README).
- Component catalog app on all three UIs (showcase for README + screenshot tests).
- Shared screen components (scaffold, skeletons, state message, list row, labeled amount, avatar, section header,
  overlay dialogs) and their SwiftUI twins: see [ADR-017](ADR-017-screen-template-and-ui-patterns.md).

### Brand
- Direction **A · Electric indigo**, **dark-first** (dark theme is the primary design target; light theme fully supported).
- Font: **Geist** 1.900 (Vercel), SIL OFL 1.1; **static faces** Regular 400 / Medium 500 / SemiBold 600 (`design/fonts/`, same files on both platforms — more predictable than a variable font across Compose Android/iOS and SwiftUI). Cyrillic incl. Ukrainian, the hryvnia sign and the true minus sign (U+2212) verified; tabular figures via `tnum`. iOS refers to faces by PostScript name (`Geist-Medium`), because family names differ per static face.

### Fintech rules
- Amounts always use tabular figures (`tnum`).
- Sign is never conveyed by color alone: explicit `+`/`−` and an accessibility label ("you are owed" / "you owe").
- Amounts must survive 200% font scale / largest Dynamic Type without truncation.

## Draft token values
### Semantic colors (dark / light)
| Token | Dark | Light |
|---|---|---|
| `bg.canvas` | #0E0E14 | #F6F6FA |
| `surface.default` | #17171F | #FFFFFF |
| `surface.raised` | #1F1F2A | #FFFFFF |
| `surface.muted` | #2A2A36 | #E4E4EC |
| `text.primary` | #F5F5FA | #14141C |
| `text.secondary` | #9A9AB0 | #5F5F73 |
| `border.subtle` | #2A2A36 | #E4E4EC |
| `brand.primary` / `on.brand` | #5B5BF0 / #FFFFFF | #4B4BE0 / #FFFFFF |
| `accent.mint` | #2EE6A6 | #0E9F6E |
| `amount.positive` | #2EE6A6 | #0B8457 |
| `amount.negative` | #FF5C7A | #D12A4A |
| `status.warning` | #FFB547 | #A86500 |
| `focus.ring` | #8C8CFF | #4B4BE0 |

### Typography (Geist; size/line height)
`display` 40/48 · `headline` 28/34 · `title` 20/26 · `body` 16/24 · `label` 14/20 · `caption` 12/16 · `amount.hero` 40/48 tnum · `amount.row` 16/24 tnum. Weights: 400, 500, 600.

### Dimensions
- Spacing (4pt grid, t-shirt names): `xxs` 4, `xs` 8, `sm` 12, `md` 16, `lg` 24, `xl` 32, `xxl` 48, `xxxl` 64.
- Radius: `sm` 8, `md` 12, `lg` 16, `xl` 24, `full`.
- Min touch target: 48dp (Android) / 44pt (iOS).

### Motion
Durations: `fast` 120ms, `base` 220ms, `slow` 360ms. Easing: `standard` cubic-bezier(0.2, 0, 0, 1), `emphasized` cubic-bezier(0.3, 0, 0, 1). Respect reduced-motion settings on both platforms.
