// Exchange rates presentation (ADR-003, ADR-005, ADR-023): ViewModels and UI state. Pure Kotlin — consumed by Compose
// AND SwiftUI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.presentation)
            // `api`: RatesRoute implements Route, and UIs (Compose entries, Swift router) work with both.
            api(projects.core.navigation)
            // `implementation`: domain types stay out of the public API (ViewModel constructors are internal).
            implementation(projects.feature.rates.domain)
            // The default base currency (ADR-025).
            implementation(projects.feature.settings.api)
            implementation(libs.koin.coreViewmodel)
        }
        commonTest.dependencies {
            implementation(projects.core.testing)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
        }
    }
}
