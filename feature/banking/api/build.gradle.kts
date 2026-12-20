// Banking's public surface for other mini-apps (ADR-004, ADR-029): read-only card payments, which the Budget
// imports. Pure Kotlin. Changing Banking stays inside the feature.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: payments are Money with a date, sources return Flow.
            api(projects.shared.kernel)
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.datetime)
        }
    }
}
