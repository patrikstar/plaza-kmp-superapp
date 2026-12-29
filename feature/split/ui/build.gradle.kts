// Split Compose UI (shared by Android and the iOS-Compose app). The SwiftUI app has its own screens in Swift.
plugins {
    alias(libs.plugins.plaza.kmp.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.camera)
            implementation(projects.core.designsystem)
            implementation(projects.feature.split.presentation)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.koin.composeViewmodel)
            // Draws the QR code of a group (ADR-053).
            implementation(libs.qrose)
            // `api`: splitEntries() extends Navigation 3's EntryProviderScope.
            api(libs.androidx.navigation3.ui)
        }
        androidMain.dependencies {
            // Reads QR codes from the camera; iOS has it in AVFoundation.
            implementation(libs.androidx.camera.mlkitVision)
            implementation(libs.mlkit.barcodeScanning)
        }
    }
}

compose.resources {
    // Explicit, so the generated `Res` package doesn't change if the module's Gradle group ever does.
    packageOfResClass = "io.github.patrikstar.plaza.feature.split.ui.resources"
    publicResClass = false
}
