// Budget Compose UI (shared by Android and the iOS-Compose app). The SwiftUI app will get its own screens in Swift.
plugins {
    alias(libs.plugins.plaza.kmp.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.designsystem)
            implementation(projects.feature.budget.presentation)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.koin.composeViewmodel)
            // `api`: budgetEntries() extends Navigation 3's EntryProviderScope; budgetMiniAppAppearance is a design-system type.
            api(libs.androidx.navigation3.ui)
            api(projects.core.designsystem)
        }
    }
}

compose.resources {
    // Explicit, so the generated `Res` package doesn't change if the module's Gradle group ever does.
    packageOfResClass = "io.github.patrikstar.plaza.feature.budget.ui.resources"
    publicResClass = false
}
