// Split client domain (ADR-003): models and repository interfaces. Knows nothing about Ktor, DB or UI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: domain models expose Money/Currency, repositories expose Flow.
            api(projects.shared.kernel)
            api(libs.kotlinx.coroutines.core)
            // `api`: repositories return Outcome (ADR-009).
            api(projects.core.common)
        }
    }
}
