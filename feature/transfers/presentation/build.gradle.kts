// Transfers presentation (ADR-003, ADR-005, ADR-047): ViewModels and UI state. Pure Kotlin — consumed by Compose and by
// SwiftUI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.presentation)
            // `api`: the route classes implement Route, and UIs work with both.
            api(projects.feature.transfers.api)
            // `implementation`: domain types stay out of the public API (ViewModel constructors are internal).
            implementation(projects.feature.transfers.domain)
            // Where the money comes from; after a transfer its history opens.
            implementation(projects.feature.accounts.api)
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
        }
    }
}
