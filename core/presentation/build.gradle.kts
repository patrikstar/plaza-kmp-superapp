// Base MVI contract for all presentation modules (ADR-005). Pure Kotlin: no Compose, no SwiftUI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: subclasses expose ViewModel, StateFlow and Flow in their own public API.
            api(libs.androidx.lifecycle.viewmodel)
            api(libs.kotlinx.coroutines.core)
            // `api`: MoneyFormatter takes kernel Money (ADR-003: presentation may depend on kernel).
            api(projects.shared.kernel)
            // `api`: AppError (ADR-009) is part of the protected API (`showError(AppError)`); its codes map
            // failures to overlay dialogs.
            api(projects.core.common)
            implementation(libs.koin.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
        }
    }
}
