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
            implementation(projects.app.databaseTesting)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
        }
    }
}
