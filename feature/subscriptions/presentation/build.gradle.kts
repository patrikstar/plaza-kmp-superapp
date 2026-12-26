// The presentation of subscriptions (ADR-003, ADR-005, ADR-052): the list with its totals, the catalogue and the form.
// Pure Kotlin — consumed by Compose and, with the SwiftUI catch-up, by SwiftUI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.presentation)
            // `api`: SubscriptionsRoute implements Route, and UIs work with both.
            api(projects.core.navigation)
            // `implementation`: domain types stay out of the public API (ViewModel constructors are internal).
            implementation(projects.feature.subscriptions.domain)
            implementation(libs.kotlinx.datetime)
            // The currency a new subscription starts with.
            implementation(projects.feature.settings.api)
            implementation(libs.koin.coreViewmodel)
            // @InjectedParam (routes as ViewModel parameters).
            implementation(libs.koin.annotations)
        }
        commonTest.dependencies {
            implementation(libs.turbine)
            implementation(projects.core.testing)
            implementation(projects.feature.rates.api)
            implementation(projects.feature.accounts.api)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
