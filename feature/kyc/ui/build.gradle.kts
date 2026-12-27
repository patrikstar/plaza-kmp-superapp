// The identity check in Compose (shared by Android and the iOS-Compose app). The SwiftUI app will get its own screens.
plugins {
    alias(libs.plugins.plaza.kmp.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.designsystem)
            implementation(projects.feature.kyc.presentation)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.koin.composeViewmodel)
            // `api`: kycEntries() extends Navigation 3's EntryProviderScope; kycMiniAppAppearance is a design-system type.
            api(libs.androidx.navigation3.ui)
            api(projects.core.designsystem)
        }
        iosMain.dependencies {
            // UIImage.redrawn() and toJpeg() for the camera.
            implementation(projects.core.common)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.camera.camera2)
            implementation(libs.androidx.camera.compose)
            implementation(libs.androidx.camera.lifecycle)
        }
    }
}

compose.resources {
    // Explicit, so the generated `Res` package doesn't change if the module's Gradle group ever does.
    packageOfResClass = "io.github.patrikstar.plaza.feature.kyc.ui.resources"
    publicResClass = false
}
