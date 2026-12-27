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
            implementation(projects.app.databaseTesting)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
        }
    }
}
