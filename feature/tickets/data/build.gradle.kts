// The data layer of tickets (ADR-056): the server sells them, and the app database has a complete copy of mine.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.tickets.domain)
            implementation(projects.feature.tickets.database)
            implementation(projects.feature.tickets.contract)
            implementation(projects.core.network)
            implementation(projects.core.datastore)
            implementation(libs.koin.core)
        }
        commonTest.dependencies {
            // The real app database, in memory (ADR-027).
            implementation(projects.app.databaseTesting)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
            implementation(libs.okio.fakefilesystem)
        }
    }
}
