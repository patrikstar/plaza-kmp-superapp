import com.github.takahirom.roborazzi.ExperimentalRoborazziApi

// Screenshot tests (ADR-049): every @Preview of the app is a picture in `screenshots/`. Runs on the JVM, by hand and not
// in CI. An Android library and not a KMP one on purpose: CI runs `testAndroidHostTest` in every module that has it.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.roborazzi)
    alias(libs.plugins.plaza.ktlint)
}

android {
    namespace = "io.github.patrikstar.plaza.tests.screenshots"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
    }
    testOptions {
        unitTests {
            // Fonts, strings and icons of the design system are Android assets.
            isIncludeAndroidResources = true
            all { test ->
                test.maxParallelForks = 4
                test.maxHeapSize = "2g"
                test.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
            }
        }
    }
}

roborazzi {
    outputDir.set(layout.projectDirectory.dir("screenshots"))
    @OptIn(ExperimentalRoborazziApi::class)
    generateComposePreviewRobolectricTests {
        enable = true
        packages = listOf("io.github.patrikstar.plaza")
        includePrivatePreviews = true
        generatedTestClassCount = 4
        renderScale = 0.5
        robolectricConfig = mapOf(
            // The newest Android that Robolectric can draw; the app's own target may be ahead of it.
            "sdk" to "[36]",
            "qualifiers" to "\"w411dp-h891dp-420dpi\"",
        )
    }
}

dependencies {
    testImplementation(projects.app.catalog)
    testImplementation(projects.app.shell)
    testImplementation(projects.core.designsystem)
    testImplementation(projects.feature.accounts.ui)
    testImplementation(projects.feature.applock.ui)
    testImplementation(projects.feature.auth.ui)
    testImplementation(projects.feature.banking.ui)
    testImplementation(projects.feature.budget.ui)
    testImplementation(projects.feature.chat.ui)
    testImplementation(projects.feature.kyc.ui)
    testImplementation(projects.feature.marketplace.ui)
    testImplementation(projects.feature.profile.ui)
    testImplementation(projects.feature.rates.ui)
    testImplementation(projects.feature.settings.ui)
    testImplementation(projects.feature.split.ui)
    testImplementation(projects.feature.loans.ui)
    testImplementation(projects.feature.subscriptions.ui)
    testImplementation(projects.feature.tickets.ui)
    testImplementation(projects.feature.transfers.ui)

    testImplementation(libs.compose.runtime)
    testImplementation(libs.compose.ui)
    testImplementation(libs.compose.uiTestJunit4)
    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi.core)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.previewScannerSupport)
    testImplementation(libs.previewScanner)
}
