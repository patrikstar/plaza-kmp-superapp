// The identity check's presentation (ADR-003, ADR-005, ADR-037): the application's status and its form, step by step.
// Pure Kotlin — consumed by Compose and, with the SwiftUI catch-up, by SwiftUI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.presentation)
            // `api`: KycRoute implements Route, and UIs work with both.
            api(projects.core.navigation)
            // `implementation`: domain types stay out of the public API (ViewModel constructors are internal).
            implementation(projects.feature.kyc.domain)
            implementation(libs.koin.coreViewmodel)
        }
        commonTest.dependencies {
            implementation(projects.core.testing)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
