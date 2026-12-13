// Compose app shell (ADR-004, ADR-008, ADR-016), shared by the Android app and the iOS-Compose app:
// theme + Navigation 3 host. Knows no feature: assemblers pass each feature's entries in.
// Later: tab host and mini-app registry.
plugins {
    alias(libs.plugins.plaza.kmp.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.designsystem)
            // `api`: PlazaApp's parameter is EntryProviderScope<Route> — callers need both types.
            api(projects.core.navigation)
            api(libs.androidx.navigation3.ui)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.androidx.lifecycle.viewmodelNavigation3)
            implementation(libs.koin.compose)
        }
    }
}
