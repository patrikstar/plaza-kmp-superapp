// Split's public surface for other mini-apps (ADR-004, ADR-026): read-only groups and my share of each expense.
// Pure Kotlin. Changing Split stays inside the feature.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: shares are Money, sources return Flow.
            api(projects.shared.kernel)
            api(libs.kotlinx.coroutines.core)
        }
    }
}
