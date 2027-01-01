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
        // ADR-015. versionName: `plaza.version` in gradle.properties, changed by hand (same value as
        // iosApp/Plaza/Version.xcconfig). versionCode: set per variant below.
        versionName = providers.gradleProperty("plaza.version").get()
        versionCode = 1
        buildConfigField("String", "SERVER_URL", "\"${providers.gradleProperty("plaza.serverUrl").get()}\"")
    }

    buildFeatures {
        // Off by default since AGP 8; needed for AppInfo (version, debug flag) and the server's address.
        buildConfig = true
    }

    testOptions {
        // The UI tests run the real app on Robolectric (ADR-049): fonts and strings are Android assets.
        unitTests.isIncludeAndroidResources = true
    }
}

// ADR-015. versionCode = the build number CI reserves (-Pplaza.buildNumber=<n>). Locally it's 1; a CI build without
// it fails by design, so no build can leave CI with a number that wasn't handed out.
// - Inputs (`plaza.buildNumber`, `CI`) are read eagerly: both become configuration-cache inputs, so a cache entry
//   from a local run is never reused with CI=true (and vice versa).
// - The check runs lazily inside `provider {}`: only tasks that need the version code evaluate it, so Gradle runs
//   under Xcode (iOS framework, CI=true on CI) aren't affected.
//   Don't rewrite it as gradleProperty(...).map(...).orElse(provider { error }) — the configuration cache
//   evaluates the orElse fallback even when the property is set.
val buildNumberArg: String? = providers.gradleProperty("plaza.buildNumber").orNull
val isCi: Boolean = providers.environmentVariable("CI").isPresent
val buildNumber: Provider<Int> = provider {
    when {
        buildNumberArg != null -> requireNotNull(buildNumberArg.toIntOrNull()?.takeIf { it in 1..2_100_000_000 }) {
            "plaza.buildNumber must be an integer in 1..2100000000 (Google Play limit), was '$buildNumberArg'"
        }
        isCi -> error("CI builds must pass -Pplaza.buildNumber=<n> (docs/ci.md -> Versioning)")
        else -> 1
    }
}

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output -> output.versionCode.set(buildNumber) }
    }
}

dependencies {
    implementation(projects.app.demoPhotos)
    implementation(projects.app.graph)
    implementation(projects.app.shell)
    implementation(projects.core.common)
    implementation(projects.core.database)
    implementation(projects.core.datastore)
    implementation(projects.core.designsystem)
    implementation(projects.core.navigation)
    implementation(projects.core.network)
    implementation(projects.core.presentation)
    implementation(projects.feature.accounts.data)
    implementation(projects.feature.accounts.presentation)
    implementation(projects.feature.accounts.ui)
    implementation(projects.feature.applock.data)
    implementation(projects.feature.applock.domain)
    implementation(projects.feature.applock.presentation)
    implementation(projects.feature.applock.ui)
    implementation(projects.feature.auth.data)
    implementation(projects.feature.auth.presentation)
    implementation(projects.feature.auth.ui)
    implementation(projects.feature.profile.data)
    implementation(projects.feature.profile.presentation)
    implementation(projects.feature.profile.ui)
    implementation(projects.feature.banking.presentation)
    implementation(projects.feature.banking.ui)
    implementation(projects.feature.budget.data)
    implementation(projects.feature.budget.presentation)
    implementation(projects.feature.budget.ui)
    implementation(projects.feature.chat.data)
    implementation(projects.feature.chat.presentation)
    implementation(projects.feature.chat.ui)
    implementation(projects.feature.kyc.data)
    implementation(projects.feature.kyc.presentation)
    implementation(projects.feature.kyc.ui)
    implementation(projects.feature.marketplace.data)
    implementation(projects.feature.marketplace.presentation)
    implementation(projects.feature.marketplace.ui)
    implementation(projects.feature.rates.data)
    implementation(projects.feature.rates.presentation)
    implementation(projects.feature.rates.ui)
    implementation(projects.feature.settings.data)
    implementation(projects.feature.settings.presentation)
    implementation(projects.feature.settings.ui)
    implementation(projects.feature.split.data)
    implementation(projects.feature.split.presentation)
    implementation(projects.feature.split.ui)
    implementation(projects.feature.loans.data)
    implementation(projects.feature.loans.presentation)
    implementation(projects.feature.loans.ui)
    implementation(projects.feature.subscriptions.data)
    implementation(projects.feature.subscriptions.presentation)
    implementation(projects.feature.subscriptions.ui)
    implementation(projects.feature.tickets.data)
    implementation(projects.feature.tickets.presentation)
    implementation(projects.feature.tickets.ui)
    implementation(projects.feature.transfers.data)
    implementation(projects.feature.transfers.presentation)
    implementation(projects.feature.transfers.ui)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.koin.android)
    implementation(libs.compose.runtime)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)

    testImplementation(libs.compose.uiTestJunit4)
    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
    // The bundled SQLite for the JVM: Android's build of it only loads on a device.
    testImplementation(libs.sqlite.bundledJvm)
}
