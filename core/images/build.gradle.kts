// Pictures from our server (ADR-050): Coil's loader and its caches, over the client that has the access token. No Compose:
// the design system's `PlazaPhoto` shows them, and SwiftUI's own one reads the bytes (`ServerImages.read`).
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: ServerImages is made with a ServerClient.
            api(projects.core.network)
            // `api`: ServerImages.install takes Coil's PlatformContext.
            api(libs.coil.loader)
            implementation(libs.coil.networkKtor)
        }
        commonTest.dependencies {
            implementation(libs.ktor.client.mock)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
