plugins {
    alias(libs.plugins.plaza.android.application)
    alias(libs.plugins.plaza.android.compose)
    // Entry point (startKoin) lives here: the full graph of all listed modules is validated when this module compiles.
    alias(libs.plugins.koin.compiler)
}

android {
    namespace = "io.github.patrikstar.plaza"

    defaultConfig {
        applicationId = "io.github.patrikstar.plaza"
        versionCode = 1
        versionName = "0.1.0"
    }

    buildFeatures {
        // Off by default since AGP 8; needed for AppInfo (version, debug flag).
        buildConfig = true
    }
}

dependencies {
    implementation(projects.app.shell)
    implementation(projects.core.common)
    implementation(projects.core.designsystem)
    implementation(projects.core.navigation)
    implementation(projects.core.presentation)
    implementation(projects.feature.split.data)
    implementation(projects.feature.split.presentation)
    implementation(projects.feature.split.ui)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.koin.android)
    implementation(libs.compose.runtime)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
}
