// Banking data layer (ADR-029, ADR-036): the bank is on the server; the app database (ADR-027) has a copy that can be read
// offline. Its tables are in `feature:banking:database`.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.banking.domain)
            implementation(projects.feature.banking.database)
            implementation(projects.feature.banking.contract)
            implementation(projects.core.network)
            // Implements CardPaymentsSource for other mini-apps (ADR-029).
            implementation(projects.feature.banking.api)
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
