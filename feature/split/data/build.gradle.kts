// Split data layer (ADR-003): the repository over the app database (ADR-027), and the sync that sends what was done here
// to the server and brings back what the others did (ADR-053). Split's tables are in `feature:split:database`.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.split.domain)
            implementation(projects.feature.split.database)
            implementation(projects.feature.split.contract)
            implementation(projects.core.network)
            // Implements SplitExpensesSource for other mini-apps (ADR-026).
            implementation(projects.feature.split.api)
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
