// Exchange rates Compose UI (shared by Android and the iOS-Compose app). The SwiftUI app has its own screens in Swift.
plugins {
    alias(libs.plugins.plaza.kmp.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.designsystem)
            implementation(projects.feature.rates.presentation)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.koin.composeViewmodel)
            // `api`: ratesEntries() extends Navigation 3's EntryProviderScope; ratesMiniAppAppearance is a design-system type.
            api(libs.androidx.navigation3.ui)
            api(projects.core.designsystem)
        }
    }
}

compose.resources {
    // Explicit, so the generated `Res` package doesn't change if the module's Gradle group ever does.
    packageOfResClass = "io.github.patrikstar.plaza.feature.rates.ui.resources"
    publicResClass = false
}
