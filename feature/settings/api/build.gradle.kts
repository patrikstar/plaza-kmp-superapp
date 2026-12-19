// Settings' public surface for other features and the shell (ADR-004, ADR-025): the settings model and a read-only
// source. Pure Kotlin. Writing settings stays inside the feature.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: AppSettings holds a Currency.
            api(projects.shared.kernel)
            // `api`: AppSettingsSource returns a Flow.
            api(libs.kotlinx.coroutines.core)
        }
    }
}
