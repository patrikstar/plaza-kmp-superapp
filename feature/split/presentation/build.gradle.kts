// Split presentation (ADR-003, ADR-005): ViewModels and UI state. Pure Kotlin — consumed by Compose AND SwiftUI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.presentation)
            // `api`: SplitRoute implements Route, and UIs (Compose entries, Swift router) work with both.
            api(projects.core.navigation)
            // `api`: a route carries the bank payment that becomes an expense (ADR-054).
            api(projects.feature.split.api)
            // `implementation`: domain types stay out of the public API (ViewModel constructors are internal),
            // so they don't leak into the Swift header either.
            implementation(projects.feature.split.domain)
            // The default currency of a new group (ADR-025).
            implementation(projects.feature.settings.api)
            // A bank payment in another currency than the group's.
            implementation(projects.feature.rates.api)
            implementation(libs.koin.coreViewmodel)
            // @InjectedParam (runtime parameters such as GroupDetailsViewModel's groupId).
            implementation(libs.koin.annotations)
        }
        commonTest.dependencies {
            implementation(projects.core.testing)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
        }
    }
}
