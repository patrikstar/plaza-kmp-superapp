// Accounts domain (ADR-003, ADR-029, ADR-047): what can be done with accounts and cards, and its rules. The models are in
// `feature:accounts:api`. Knows nothing about Room, paging or UI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: the repository is the source other features read, and more.
            api(projects.feature.accounts.api)
        }
    }
}
