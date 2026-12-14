# design

- `tokens/`: W3C DTCG JSON, the single source for colors, type, dimensions, motion (ADR-010).
  Screens use semantic tokens; light and dark must have the same keys.
- After editing run `./gradlew generateDesignTokens`; the build fails on WCAG contrast violations
  (`contrast.json`). Commit the regenerated Swift files.
- `brand/`: icon and launch assets; their colors are duplicated in Android `colors.xml` and `Launch.xcassets`
  (ADR-013) — update all three.
