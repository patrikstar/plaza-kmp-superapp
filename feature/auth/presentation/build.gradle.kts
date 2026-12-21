// Auth presentation (ADR-003, ADR-005): ViewModels and UI state. Pure Kotlin — consumed by Compose AND SwiftUI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.presentation)
            // `api`: AuthRoute implements Route, and UIs (Compose entries, Swift router) work with both.
            api(projects.core.navigation)
            // `implementation`: domain types stay out of the public API (ViewModel constructors are internal),
            // so they don't leak into the Swift header either.
            implementation(projects.feature.auth.domain)
            implementation(libs.koin.coreViewmodel)
            // @InjectedParam (runtime parameters such as VerifyCodeViewModel's challengeId).
            implementation(libs.koin.annotations)
        }
        commonTest.dependencies {
            implementation(projects.core.testing)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
        }
    }
}
