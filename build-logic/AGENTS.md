# build-logic

- `convention/`: `plaza.kmp.library` (Android + iosArm64 + iosSimulatorArm64, `explicitApi()`, `withHostTest {}`,
  `kotlin("test")`, Maven group from module path — keeps Kotlin/Native klib names unique), `plaza.kmp.compose`,
  `plaza.server` (Kotlin/JVM modules of the Ktor server),
  `plaza.android.application`, `plaza.android.compose`, `plaza.design.tokens`, `plaza.screen.generator`.
- `design-tokens/`, `screen-generator/`: pure Kotlin, no Gradle API, unit-tested (`./gradlew -p build-logic test`).
- No extra libraries here (KotlinPoet, JSON libs): every dependency lands on all build script classpaths (ADR-010).
- Plugins compile against AGP/KGP as `compileOnly`; versions come from the main catalog.
- Screen generator only creates files and prints registrations; it never edits existing files (ADR-017 §7).
