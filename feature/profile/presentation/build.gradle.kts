// Profile presentation (ADR-003, ADR-005): ViewModels and UI state. Pure Kotlin — consumed by Compose AND SwiftUI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.presentation)
            // `api`: ProfileRoute implements Route, and UIs (Compose entries, Swift router) work with both.
            api(projects.core.navigation)
            // `implementation`: these types stay out of the public API, and so out of the Swift header.
            implementation(projects.feature.auth.api)
            implementation(projects.feature.profile.domain)
            implementation(libs.koin.coreViewmodel)
            // @InjectedParam (runtime parameters such as EditProfileViewModel's route).
            implementation(libs.koin.annotations)
        }
        commonTest.dependencies {
            implementation(projects.core.testing)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
        }
    }
}
