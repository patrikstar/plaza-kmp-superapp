// Umbrella framework for the iOS-Compose app (ADR-004, ADR-006): links all shared Compose UI into ONE
// Kotlin framework. iOS only — Android consumes the modules directly.
// Obj-C export without SKIE: Swift only calls MainViewController().
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "SharedCompose"
            // Static: linked into the app binary at build time — faster app launch than a dynamic framework,
            // and nothing to embed separately.
            isStatic = true
        }
    }

    sourceSets {
        iosMain.dependencies {
            implementation(projects.app.catalog)
            implementation(projects.core.designsystem)
            implementation(libs.compose.runtime)
            implementation(libs.compose.ui)
        }
    }
}
