# Plaza brand assets

Source of truth for the app icon and launch screens (ADR-013). Mark: **"Meeting point"** —
four people (dots) around a shared center (mint): splitting, meeting, a super app's hub.

## Geometry (relative to a 120-unit icon tile)

| Element | Size | Position |
|---|---|---|
| Outer dots ×4 | r = 10 | distance 28 from center (top, right, bottom, left) |
| Center dot | r = 12 | center |
| Glyph bounds | ⌀ 76 | ≈ 63% of the tile |

## Colors (mirror design tokens — update both when tokens change)

| Use | Token | Hex |
|---|---|---|
| Icon background | `palette.indigo.600` (= `brand.primary` light) | `#4B4BE0` |
| Dots | `palette.neutral.0` | `#FFFFFF` |
| Center | `palette.mint.400` (= `accent.mint`) | `#2EE6A6` |
| Launch background light | `bg.canvas` light = `palette.neutral.50` | `#F6F6FA` |
| Launch background dark | `bg.canvas` dark = `palette.neutral.950` | `#0E0E14` |

## Files

| File | Used by |
|---|---|
| `plaza-app-icon.svg` | full icon, 1024×1024, square (platforms apply their own mask) — README, store, previews |
| `plaza-mark.svg` | glyph only, transparent — launch screens, docs |
| `icon-composer/dots.svg`, `icon-composer/center.svg` | layers for the iOS Icon Composer file (`AppIcon.icon`) |
| `app/android/src/main/res/drawable/ic_launcher_*.xml` | Android adaptive + themed icon (hand-converted vectors, 108dp canvas) |
| `app/shell/.../splash/` (`MarkGeometry`, `SplashColors`) | the animated splash after the system one (geometry and colors repeated in code) |
