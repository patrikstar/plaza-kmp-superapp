// Component catalog: a developer showcase of the design system, shared by the Android app
// and the iOS-Compose app (and later used for screenshot tests and README images).
plugins {
    alias(libs.plugins.plaza.kmp.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.designsystem)
            // ScreenOverlays demo uses the presentation overlay model.
            implementation(projects.core.presentation)
        }
    }
}
