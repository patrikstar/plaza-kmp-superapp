// Settings domain (ADR-003, ADR-025): the writable repository. Knows nothing about DataStore or UI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: SettingsRepository extends AppSettingsSource and takes its types.
            api(projects.feature.settings.api)
            // `api`: writes return Outcome (ADR-009).
            api(projects.core.common)
        }
    }
}
