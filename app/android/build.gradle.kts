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
        // ADR-015. Version: `plaza.version` in gradle.properties (bumped by release-please).
        // Build number: passed by CI as -Pplaza.buildNumber=<n>; local builds are always 1.
        versionName = providers.gradleProperty("plaza.version").get()
        versionCode = providers.gradleProperty("plaza.buildNumber").orElse("1").get().let { raw ->
            requireNotNull(raw.toIntOrNull()?.takeIf { it > 0 }) { "plaza.buildNumber must be a positive integer, was '$raw'" }
        }
    }

    buildFeatures {
        // Off by default since AGP 8; needed for AppInfo (version, debug flag).
        buildConfig = true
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
