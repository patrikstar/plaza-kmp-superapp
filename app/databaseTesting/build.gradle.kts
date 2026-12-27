// The app's database for the data layers' tests (ADR-027): in memory, on a real SQLite. A test dependency only.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: the tests take DAOs from the database.
            api(projects.app.database)
        }
        // The bundled driver's desktop build on the JVM (Android's own SQLite only exists on a device), its native build on iOS.
        androidMain.dependencies {
            implementation(libs.sqlite.bundledJvm)
        }
        iosMain.dependencies {
            implementation(libs.sqlite.bundled)
        }
    }
}
