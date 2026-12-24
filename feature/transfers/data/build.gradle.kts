// Data layer of transfers (ADR-030, ADR-036, ADR-047): the server moves the money; the app database (ADR-027) has a copy of
// payments and requests that can be read offline. Its tables are in `feature:transfers:database`.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.transfers.domain)
            implementation(projects.feature.transfers.database)
            implementation(projects.feature.transfers.contract)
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
