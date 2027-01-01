// The app's one Room database (ADR-027): lists every feature's tables and generates their DAOs. Features keep their
// entities and DAOs in `feature:<f>:database`; only `app:graph` (and data-layer tests) see this module. The schema of
// every version is exported to `schemas/` and committed.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    // Room's database constructor is an `expect object` (no reflection on Kotlin/Native); expect/actual classes are
    // still Beta and warn, which fails the build (warnings are errors).
    compilerOptions.freeCompilerArgs.add("-Xexpect-actual-classes")

    sourceSets {
        commonMain.dependencies {
            // `api`: the graph gets DAOs typed by the feature modules; data-layer tests open the database.
            api(projects.core.database)
            api(projects.feature.accounts.database)
            api(projects.feature.budget.database)
            api(projects.feature.chat.database)
            api(projects.feature.loans.database)
            api(projects.feature.marketplace.database)
            api(projects.feature.split.database)
            api(projects.feature.subscriptions.database)
            api(projects.feature.tickets.database)
            api(projects.feature.transfers.database)
            implementation(libs.koin.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
        // The schema and migration tests run on the bundled driver's desktop build: Android's own SQLite only exists on a device.
        // Not Room's MigrationTestHelper: its Android build needs instrumentation (a device), and host tests get
        // the Android build.
        getByName("androidHostTest").dependencies {
            implementation(libs.sqlite.bundledJvm)
            // The migration test reads the exported schemas.
            implementation(libs.kotlinx.serialization.json)
        }
    }
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

// One processor run per target: each gets its own generated database constructor and DAOs.
dependencies {
    add("kspAndroid", libs.room.compiler)
    add("kspIosArm64", libs.room.compiler)
    add("kspIosSimulatorArm64", libs.room.compiler)
}
