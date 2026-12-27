// The marketplace in Compose (shared by Android and the iOS-Compose app). The SwiftUI app will get its own screens.
plugins {
    alias(libs.plugins.plaza.kmp.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.marketplace.presentation)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.androidx.paging.compose)
            implementation(libs.koin.composeViewmodel)
            // `api`: marketplaceEntries() extends Navigation 3's EntryProviderScope; the appearance is a design-system type.
            api(libs.androidx.navigation3.ui)
            api(projects.core.designsystem)
        }
        iosMain.dependencies {
            // UIImage.redrawn() and toJpeg() for the picked photos.
            implementation(projects.core.common)
        }
        androidMain.dependencies {
            // The system's photo picker.
            implementation(libs.androidx.activity.compose)
            // Which way up a photo is.
            implementation(libs.androidx.exifinterface)
        }
    }
}

compose.resources {
    // Explicit, so the generated `Res` package doesn't change if the module's Gradle group ever does.
    packageOfResClass = "io.github.patrikstar.plaza.feature.marketplace.ui.resources"
    publicResClass = false
}
