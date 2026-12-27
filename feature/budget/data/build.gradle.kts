// Budget data layer (ADR-026): the repository over Room. The database itself is in `feature:budget:database`.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.budget.domain)
            implementation(projects.feature.budget.database)
            // The budget's currency is the default one when it's first opened (ADR-025).
            implementation(projects.feature.settings.api)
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
