// Chat presentation (ADR-003, ADR-005, ADR-031): ViewModels and UI state, and the paged messages. Pure Kotlin —
// consumed by Compose and, with the SwiftUI catch-up, by SwiftUI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.presentation)
            // `api`: the screens of Chat are routes of its api, and UIs work with both.
            api(projects.core.navigation)
            api(projects.feature.chat.api)
            // `api`: the conversation ViewModel exposes Flow<PagingData<…>>, which the UIs collect.
            api(libs.androidx.paging.common)
            // `implementation`: domain types stay out of the public API (ViewModel constructors are internal).
            implementation(projects.feature.chat.domain)
            // Amount and status of the money in a message, and the sheets that move it (ADR-047).
            implementation(projects.feature.transfers.api)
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
