// The presentation of tickets (ADR-003, ADR-005, ADR-056): the search, the seats, paying, and my tickets.
// Pure Kotlin — consumed by Compose and, with the SwiftUI catch-up, by SwiftUI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.presentation)
            // `api`: TicketsRoute implements Route, and UIs work with both.
            api(projects.core.navigation)
            // `implementation`: domain types stay out of the public API (ViewModel constructors are internal).
            implementation(projects.feature.tickets.domain)
            implementation(libs.kotlinx.datetime)
            implementation(libs.koin.coreViewmodel)
            // @InjectedParam (routes as ViewModel parameters).
            implementation(libs.koin.annotations)
        }
        commonTest.dependencies {
            implementation(libs.turbine)
            implementation(projects.core.testing)
            implementation(projects.feature.accounts.api)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
