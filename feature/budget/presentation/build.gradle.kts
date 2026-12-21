// Budget presentation (ADR-003, ADR-005, ADR-026): ViewModels and UI state. Pure Kotlin — consumed by Compose and,
// with the SwiftUI catch-up, by SwiftUI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.presentation)
            // `api`: BudgetRoute implements Route, and UIs work with both.
            api(projects.core.navigation)
            // `implementation`: domain types stay out of the public API (ViewModel constructors are internal).
            implementation(projects.feature.budget.domain)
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
