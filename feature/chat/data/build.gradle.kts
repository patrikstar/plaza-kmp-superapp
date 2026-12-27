// Chat data layer (ADR-031, ADR-035): conversations over the app database, the outbox that sends to the server, and the
// live connection that brings changes back.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.chat.domain)
            implementation(projects.feature.chat.api)
            implementation(projects.feature.chat.database)
            implementation(projects.feature.chat.contract)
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
