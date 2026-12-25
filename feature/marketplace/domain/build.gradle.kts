// The marketplace's domain (ADR-003, ADR-050): listings, how to search them, and what a listing needs to be published.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: models expose Money, dates and Flow; the repository returns Outcome (ADR-009).
            api(projects.shared.kernel)
            api(projects.core.common)
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.datetime)
        }
    }
}
