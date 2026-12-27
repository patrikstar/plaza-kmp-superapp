// Split data layer (ADR-003): the repository over the app database (ADR-027). Split's tables are in
// `feature:split:database`; a server comes later (M6), with this database as its offline cache.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.split.domain)
            implementation(projects.feature.split.database)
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
