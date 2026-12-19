// Settings Compose UI (shared by Android and the iOS-Compose app). The SwiftUI app gets its screen in the SwiftUI
// catch-up (ROADMAP).
plugins {
    alias(libs.plugins.plaza.kmp.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.designsystem)
            implementation(projects.feature.settings.presentation)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.koin.composeViewmodel)
            // `api`: settingsEntries() extends Navigation 3's EntryProviderScope.
            api(libs.androidx.navigation3.ui)
        }
    }
}

compose.resources {
    // Explicit, so the generated `Res` package doesn't change if the module's Gradle group ever does.
    packageOfResClass = "io.github.patrikstar.plaza.feature.settings.ui.resources"
    publicResClass = false
}
