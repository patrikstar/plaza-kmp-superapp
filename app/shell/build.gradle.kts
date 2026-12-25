// Compose app shell (ADR-004, ADR-008, ADR-016), shared by the Android app and the iOS-Compose app:
// theme + language from Settings + Navigation 3 host. Knows no feature's screens: assemblers pass each feature's
// entries in. Reads settings only through `feature:settings:api` (ADR-025).
plugins {
    alias(libs.plugins.plaza.kmp.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.designsystem)
            implementation(projects.core.images)
            implementation(projects.feature.settings.api)
            // `api`: PlazaApp's parameter is EntryProviderScope<Route> — callers need both types.
            api(projects.core.navigation)
            api(libs.androidx.navigation3.ui)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.androidx.lifecycle.viewmodelNavigation3)
            implementation(libs.koin.compose)
            // LocalPlatformContext, to install the image loader.
            implementation(libs.coil.composeUi)
        }
    }
}
