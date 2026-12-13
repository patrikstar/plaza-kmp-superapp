// Shared navigation state (ADR-008, ADR-016): Navigator + Route marker. Pure Kotlin — rendered by Navigation 3
// on Compose and by NavigationStack on SwiftUI. No Compose, no androidx navigation types in the public API.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: Navigator exposes StateFlow.
            api(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
        }
    }
}
