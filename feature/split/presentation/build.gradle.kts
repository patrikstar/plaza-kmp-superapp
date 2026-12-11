// Split presentation (ADR-003, ADR-005): ViewModels and UI state. Pure Kotlin — consumed by Compose AND SwiftUI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.presentation)
            // `implementation`: domain types stay out of the public API (ViewModel constructors are internal),
            // so they don't leak into the Swift header either.
            implementation(projects.feature.split.domain)
            implementation(libs.koin.coreViewmodel)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
        }
    }
}
