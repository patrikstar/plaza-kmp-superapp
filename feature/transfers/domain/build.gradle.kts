// Transfers domain (ADR-003, ADR-029, ADR-030, ADR-047): money between my accounts, to other people, and requests for it.
// Knows nothing about Room or UI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: every transfer starts at an account of mine.
            api(projects.feature.accounts.api)
            api(projects.feature.transfers.api)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
