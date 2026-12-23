// App lock Compose UI (ADR-042), shared by Android and the iOS-Compose app: the gate around the screens, the PIN screens, the
// lock's settings. The SwiftUI app gets its own in the SwiftUI catch-up (ROADMAP).
plugins {
    alias(libs.plugins.plaza.kmp.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.designsystem)
            implementation(projects.feature.applock.presentation)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.koin.composeViewmodel)
            // `api`: appLockEntries() extends Navigation 3's EntryProviderScope.
            api(libs.androidx.navigation3.ui)
        }
        // Face ID and Touch ID are deferred with the rest of iOS (ADR-042).
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.biometric.compose)
        }
    }
}

compose.resources {
    // Explicit, so the generated `Res` package doesn't change if the module's Gradle group ever does.
    packageOfResClass = "io.github.patrikstar.plaza.feature.applock.ui.resources"
    publicResClass = false
}
