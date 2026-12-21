// Home presentation (ADR-022): the super-app's start screen, a grid of mini-apps. Pure Kotlin — consumed by Compose
// AND SwiftUI. A platform feature: it lists mini-apps through `MiniApp` and depends on none of them.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.presentation)
            // `api`: HomeRoute implements Route, and UIs (Compose entries, Swift router) work with both.
            api(projects.core.navigation)
            implementation(libs.koin.coreViewmodel)
        }
        commonTest.dependencies {
            implementation(projects.core.testing)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
        }
    }
}
