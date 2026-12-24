// Accounts and cards Compose UI (shared by Android and the iOS-Compose app); the SwiftUI app has its own screens in Swift.
plugins {
    alias(libs.plugins.plaza.kmp.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: BankCardView and RecentTransactionRow, which Banking shows too, take its models (ADR-047).
            api(projects.feature.accounts.presentation)
            implementation(libs.androidx.paging.compose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.koin.composeViewmodel)
            // `api`: accountsEntries() extends Navigation 3's EntryProviderScope.
            api(libs.androidx.navigation3.ui)
            api(projects.core.designsystem)
        }
    }
}

compose.resources {
    // Explicit, so the generated `Res` package doesn't change if the module's Gradle group ever does.
    packageOfResClass = "io.github.patrikstar.plaza.feature.accounts.ui.resources"
    publicResClass = false
}
