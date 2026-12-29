// Banking presentation (ADR-005, ADR-047): the main screen, which puts accounts, cards and transfers together. It has no data
// of its own, so there is no domain and no data module. Pure Kotlin — consumed by Compose and by SwiftUI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.presentation)
            // `api`: BankingRoute implements Route, and UIs work with both.
            api(projects.core.navigation)
            // `api`: the main screen shows cards and ledger lines as Accounts does (ADR-047).
            api(projects.feature.accounts.presentation)
            implementation(projects.feature.transfers.api)
            // What is owed, and the way to a loan (ADR-055).
            implementation(projects.feature.loans.api)
            // The main screen greets the user by name.
            implementation(projects.feature.auth.api)
            // `api`: OverviewUiState shows whether the bank knows the user (ADR-037).
            api(projects.feature.kyc.api)
            implementation(libs.koin.coreViewmodel)
        }
        commonTest.dependencies {
            implementation(projects.core.testing)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
        }
    }
}
