// Auth client domain (ADR-003, ADR-021): sign-in models and the repository interface. Knows nothing about Ktor, DB
// or UI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: the repository is a UserSession.
            api(projects.feature.auth.api)
            // `api`: the repository exposes StateFlow / Flow.
            api(libs.kotlinx.coroutines.core)
            // `api`: the repository returns Outcome (ADR-009).
            api(projects.core.common)
            // `api`: people live in a Country.
            api(projects.shared.kernel)
            // `api`: a new account has a birth date.
            api(libs.kotlinx.datetime)
        }
    }
}
