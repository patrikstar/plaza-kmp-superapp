// Loans in Compose (shared by Android and the iOS-Compose app); the SwiftUI app has its own screens in Swift.
plugins {
    alias(libs.plugins.plaza.kmp.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.loans.presentation)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.koin.composeViewmodel)
            // `api`: loansEntries() extends Navigation 3's EntryProviderScope.
            api(libs.androidx.navigation3.ui)
            api(projects.core.designsystem)
        }
    }
}

compose.resources {
    // Explicit, so the generated `Res` package doesn't change if the module's Gradle group ever does.
    packageOfResClass = "io.github.patrikstar.plaza.feature.loans.ui.resources"
    publicResClass = false
}
