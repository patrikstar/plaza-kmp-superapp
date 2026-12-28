// Accounts and cards presentation (ADR-003, ADR-005, ADR-029, ADR-047): ViewModels and UI state, and the paged history. Pure
// Kotlin — consumed by Compose and by SwiftUI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.presentation)
            // `api`: the route classes implement Route, and UIs work with both.
            api(projects.feature.accounts.api)
            // `api`: the history ViewModel exposes Flow<PagingData<…>>, which the UIs collect.
            api(libs.androidx.paging.common)
            // `implementation`: domain types stay out of the public API (ViewModel constructors are internal).
            implementation(projects.feature.accounts.domain)
            // Which payments are in Split already, and the way there (ADR-054).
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
