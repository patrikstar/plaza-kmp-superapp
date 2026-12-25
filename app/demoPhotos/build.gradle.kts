// Photos of the demo's listings (ADR-050). Apart from `app:demo`, which the SwiftUI app has too: Compose resources are only
// for the apps with Compose. Where the photos come from: PHOTOS.md.
plugins {
    alias(libs.plugins.plaza.kmp.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: ResourceDemoPhotos is a DemoPhotos.
            api(projects.app.demo)
        }
    }
}

compose.resources {
    packageOfResClass = "io.github.patrikstar.plaza.app.demophotos.resources"
    publicResClass = false
}
