// Banking Compose UI (shared by Android and the iOS-Compose app); the SwiftUI app has its own screens in Swift.
plugins {
    alias(libs.plugins.plaza.kmp.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.banking.presentation)
            // The cards and ledger lines on the main screen are the ones of Accounts (ADR-047).
            implementation(projects.feature.accounts.ui)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.koin.composeViewmodel)
            // `api`: bankingEntries() extends Navigation 3's EntryProviderScope and takes design-system types.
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
