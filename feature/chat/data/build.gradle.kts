// Chat data layer (ADR-031): conversations over the app database, the outbox, and the simulated people behind
// `ChatRemote`, which a server connection replaces later (M6).
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.chat.domain)
            implementation(projects.feature.chat.database)
            // Every Split group has a chat with the same people.
            implementation(projects.feature.split.api)
            // Money goes through Banking; a card in a chat follows its payment.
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
