// The camera for any feature's Compose UI (ADR-053): the permission, and a preview with one output of the caller's, such as
// photos (KYC) or QR codes (Split). The SwiftUI app has its own in Swift.
plugins {
    alias(libs.plugins.plaza.kmp.compose)
}

kotlin {
    sourceSets {
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            // `api`: CameraPreview takes a UseCase.
            api(libs.androidx.camera.lifecycle)
            implementation(libs.androidx.camera.camera2)
            implementation(libs.androidx.camera.compose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
        }
    }
}
