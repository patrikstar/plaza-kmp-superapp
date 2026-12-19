// Exchange rates domain (ADR-003, ADR-023): rate snapshots and the repository interface. Knows nothing about Ktor or UI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: snapshots expose Currency / ExchangeRate.
            api(projects.shared.kernel)
            // `api`: the repository returns Outcome (ADR-009).
            api(projects.core.common)
        }
    }
}
