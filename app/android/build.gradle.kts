plugins {
    alias(libs.plugins.plaza.android.application)
    alias(libs.plugins.plaza.android.compose)
    // Entry point (startKoin) lives here: the full graph of all listed modules is validated when this module compiles.
    alias(libs.plugins.koin.compiler)
}

android {
    namespace = "io.github.patrikstar.plaza"

    defaultConfig {
        applicationId = "io.github.patrikstar.plaza"
        // ADR-015. versionName: `plaza.version` in gradle.properties, changed by hand (same value as
        // iosApp/Plaza/Version.xcconfig). versionCode: set per variant below.
        versionName = providers.gradleProperty("plaza.version").get()
        versionCode = 1
    }

    buildFeatures {
        // Off by default since AGP 8; needed for AppInfo (version, debug flag).
        buildConfig = true
    }
}

// ADR-015. versionCode = the build number CI reserves (-Pplaza.buildNumber=<n>). Locally it's 1; a CI build without
// it fails by design, so no build can leave CI with a number that wasn't handed out.
// - `CI` is read eagerly: that makes it a configuration-cache input (a cache entry from a local run must not be
//   reused with CI=true).
// - The number itself is lazy: only tasks that need the manifest evaluate it, so Gradle runs under Xcode
//   (iOS framework, also CI=true on CI) aren't affected.
val isCi: Boolean = providers.environmentVariable("CI").isPresent
val buildNumber: Provider<Int> = providers.gradleProperty("plaza.buildNumber")
    .map { raw ->
        requireNotNull(raw.toIntOrNull()?.takeIf { it in 1..2_100_000_000 }) {
            "plaza.buildNumber must be an integer in 1..2100000000 (Google Play limit), was '$raw'"
        }
    }
    .orElse(
        provider {
            check(!isCi) { "CI builds must pass -Pplaza.buildNumber=<n> (docs/ci.md -> Versioning)" }
            1
        },
    )

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output -> output.versionCode.set(buildNumber) }
    }
}

dependencies {
    implementation(projects.app.shell)
    implementation(projects.core.common)
    implementation(projects.core.designsystem)
    implementation(projects.core.navigation)
    implementation(projects.core.presentation)
    implementation(projects.feature.split.data)
    implementation(projects.feature.split.presentation)
    implementation(projects.feature.split.ui)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.koin.android)
    implementation(libs.compose.runtime)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
}
