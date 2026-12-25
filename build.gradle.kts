// Root project: only declares plugin versions for the whole build (applied in modules via convention plugins).
// Putting them here once keeps a single classloader for AGP/KGP and avoids
// "plugin is already on the classpath with an unknown version" errors.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.kmp.library) apply false
    // Brings KGP 2.4.20 onto the classpath. AGP 9 has built-in Kotlin with an older default KGP;
    // the higher version wins, so the whole build compiles with our Kotlin version.
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.koin.compiler) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.skie) apply false
    alias(libs.plugins.roborazzi) apply false
    alias(libs.plugins.jlleitschuh.ktlint) apply false
    // `./gradlew newScreen …` (ADR-017).
    alias(libs.plugins.plaza.screen.generator)
}
