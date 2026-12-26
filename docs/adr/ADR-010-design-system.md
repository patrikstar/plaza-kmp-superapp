# ADR-010: Design system

- **Status:** Accepted (amended: warm neutrals, tints and fuller screens, see "Amendment 1")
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

## Token values
### Semantic colors (dark / light)
| Token | Dark | Light |
|---|---|---|
| `bg.canvas` | #171311 | #F8F4EF |
| `surface.default` | #231D1A | #FFFFFF |
| `surface.raised` | #2D2521 | #FFFFFF |
| `surface.muted` | #3A302A | #EDE5DC |
| `text.primary` | #F8F2EC | #1F1A17 |
| `text.secondary` | #B8AAA0 | #6B6058 |
| `border.subtle` | #3A302A | #EDE5DC |
| `brand.primary` / `on.brand` | #5B5BF0 / #FFFFFF | #4B4BE0 / #FFFFFF |
| `accent.mint` | #2EE6A6 | #0E9F6E |
| `amount.positive` | #4FE0A8 | #0B7A50 |
| `amount.negative` | #FF7F8E | #C22A3F |
| `status.warning` | #FFB547 | #A86500 |
| `focus.ring` | #8C8CFF | #4B4BE0 |
| `tint.coral` / `onTint.coral` | #4A2617 / #FFB694 | #FFE1D3 / #A63A12 |
| `tint.mint` / `onTint.mint` | #143B2C / #7BE3B6 | #D6F1E3 / #0B6846 |
| `tint.amber` / `onTint.amber` | #45320C / #FFD273 | #FFE9B8 / #7A4B00 |
| `tint.indigo` / `onTint.indigo` | #2C2B63 / #BDBCFF | #E2E1FF / #3D3DC4 |
| `tint.pink` / `onTint.pink` | #4A1D31 / #FFA9CB | #FBDCE7 / #9C1C55 |
| `tint.sky` / `onTint.sky` | #12384F / #8CD2FF | #D3EAFB / #0B5A8F |
| `bankCard.visa` | #5B5BF0 | #4B4BE0 |
| `bankCard.mastercard` | #B8431F | #C94620 |

### Typography (Geist; size/line height)
`display` 40/48 · `headline` 24/30 · `title` 20/26 · `rowTitle` 16/22 · `body` 16/24 · `label` 14/20 · `caption` 12/16 · `amount.hero` 40/48 tnum · `amount.row` 18/24 tnum. Weights: 400, 500, 600.

### Dimensions
- Spacing (4pt grid, t-shirt names): `xxs` 4, `xs` 8, `sm` 12, `md` 16, `lg` 24, `xl` 32, `xxl` 48, `xxxl` 64.
- Radius: `sm` 8, `md` 16, `lg` 20, `xl` 24, `full`.
- Min touch target: 48dp (Android) / 44pt (iOS).

### Motion
Durations: `fast` 120ms, `base` 220ms, `slow` 360ms. Easing: `standard` cubic-bezier(0.2, 0, 0, 1), `emphasized` cubic-bezier(0.3, 0, 0, 1). Respect reduced-motion settings on both platforms.

## Amendment 1 (2026-12-23): warm indigo
The app read as cold and empty: blue-grey neutrals, one accent color, large titles over nothing, thin borders, and buttons
floating over lists.

Options considered:
1. **Warm indigo** — chosen. The brand and the logo stay; the neutrals turn warm and each mini-app gets its own color.
2. A mint brand with sand neutrals: fresher, but a new logo and icon.
3. A dark, high-contrast look with one bright accent: striking, but colder still.

Decision:
- **Neutrals are warm** in both themes. `brand.primary`, `accent.mint` and the logo don't change.
- **Tints:** five pairs, `tint.*` for the background and `onTint.*` for what is on it, at least 4.5:1 (contrast lint). A mini-app
  has a fixed tint (Split coral, Exchange rates mint, Budget amber, Chat indigo, Identity check pink). People and merchants
  get one from their name (`PlazaTint.of`), so it is always the same. A tint never carries meaning by itself.
- **Bank cards** have one color per network. A frozen card is `surface.muted` and says "Frozen".
- **Cards have no border:** the surface color separates them from the canvas.
- **One compact app bar** instead of the collapsing large title, and **main actions in a bar at the bottom**
  (`PlazaScreenScaffold(actionBar = …)`) instead of a floating button that covers rows.
- Type and radius: `headline` is smaller, row titles are semibold (`rowTitle`), row amounts are larger, corners are rounder.
- Material roles that Plaza doesn't use directly (secondary, tertiary, error containers) are mapped to Plaza's colors too, so
  no default Material lilac shows up.

Consequences:
- Android. iOS-Compose gets it through shared code, not built while iOS is paused.
- SwiftUI gets the new token values with the generated Swift files; the new components come with its catch-up.
