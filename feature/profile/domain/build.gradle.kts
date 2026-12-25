// Profile domain (ADR-003, ADR-048): what the signed-in person said about themselves, and the repository interface.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: the repository exposes Flow.
            api(libs.kotlinx.coroutines.core)
            // `api`: the repository returns Outcome (ADR-009).
            api(projects.core.common)
            // `api`: people live in a Country.
            api(projects.shared.kernel)
            // `api`: people have a birth date.
            api(libs.kotlinx.datetime)
        }
    }
}
