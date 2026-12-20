// Banking Compose UI (shared by Android and the iOS-Compose app). The SwiftUI app will get its own screens in Swift.
plugins {
    alias(libs.plugins.plaza.kmp.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.designsystem)
            implementation(projects.feature.banking.presentation)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.androidx.paging.compose)
            implementation(libs.koin.composeViewmodel)
            // `api`: bankingEntries() extends Navigation 3's EntryProviderScope; bankingMiniAppAppearance is a
            // design-system type.
            api(libs.androidx.navigation3.ui)
            api(projects.core.designsystem)
        }
    }
}

compose.resources {
    // Explicit, so the generated `Res` package doesn't change if the module's Gradle group ever does.
    packageOfResClass = "io.github.patrikstar.plaza.feature.banking.ui.resources"
    publicResClass = false
}
