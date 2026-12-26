// The data layer of subscriptions (ADR-052): the server has them, and the app database a complete copy.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.subscriptions.domain)
            implementation(projects.feature.subscriptions.database)
            implementation(projects.feature.subscriptions.contract)
            implementation(projects.core.network)
            implementation(libs.koin.core)
        }
        commonTest.dependencies {
            // The real app database, in memory (ADR-027).
            implementation(projects.app.database)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
        }
        // Tests run on a real in-memory SQLite: the bundled driver's desktop build on the JVM (Android's own SQLite
        // only exists on a device), its native build on iOS.
        getByName("androidHostTest").dependencies {
            implementation(libs.sqlite.bundledJvm)
        }
        iosTest.dependencies {
            implementation(libs.sqlite.bundled)
        }
    }
}
