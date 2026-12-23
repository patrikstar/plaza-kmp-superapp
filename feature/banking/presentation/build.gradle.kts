// Banking presentation (ADR-003, ADR-005, ADR-029): ViewModels and UI state, and the paged history. Pure Kotlin —
// consumed by Compose and, with the SwiftUI catch-up, by SwiftUI.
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
            // `api`: the history ViewModel exposes Flow<PagingData<…>>, which the UIs collect.
            api(libs.androidx.paging.common)
            // `implementation`: domain types stay out of the public API (ViewModel constructors are internal).
            implementation(projects.feature.banking.domain)
            // The main screen greets the user by name.
            implementation(projects.feature.auth.api)
            // `api`: OverviewUiState shows whether the bank knows the user (ADR-037).
            api(projects.feature.kyc.api)
            // People from my Split groups, suggested as recipients (ADR-030).
            implementation(projects.feature.split.api)
            implementation(libs.koin.coreViewmodel)
            // @InjectedParam (routes as ViewModel parameters).
            implementation(libs.koin.annotations)
        }
        commonTest.dependencies {
            implementation(projects.core.testing)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
            implementation(libs.androidx.paging.testing)
        }
    }
}
