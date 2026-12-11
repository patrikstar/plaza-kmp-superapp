plugins {
    alias(libs.plugins.plaza.android.application)
    alias(libs.plugins.plaza.android.compose)
}

android {
    namespace = "io.github.patrikstar.plaza"

    defaultConfig {
        applicationId = "io.github.patrikstar.plaza"
        versionCode = 1
        versionName = "0.1.0"
    }
}

dependencies {
    implementation(projects.app.catalog)
    implementation(projects.core.designsystem)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.compose.runtime)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
}
