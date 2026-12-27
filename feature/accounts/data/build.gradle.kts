// Data layer of accounts and cards (ADR-029, ADR-036): the bank is on the server; the app database (ADR-027) has a copy that can be read
// offline. Its tables are in `feature:accounts:database`.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.accounts.domain)
            implementation(projects.feature.accounts.database)
            implementation(projects.feature.accounts.contract)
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
