// Budget's Room database (ADR-026): entities, DAO and the @Database class, compiled by Room's KSP processor for each
// target. Seen only by `feature:budget:data` and the assemblers. The schema of every version is exported to
// `schemas/` and committed: the input for migration tests later.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

kotlin {
    // Room's database constructor is an `expect object` (no reflection on Kotlin/Native); expect/actual classes are
    // still Beta and warn, which fails the build (warnings are errors).
    compilerOptions.freeCompilerArgs.add("-Xexpect-actual-classes")

    sourceSets {
        commonMain.dependencies {
            // `api`: the data module calls the DAO (Flow, RoomDatabase) and builds the database with core:database.
            api(projects.core.database)
            api(libs.kotlinx.coroutines.core)
        }
    }
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

// One processor run per target: each gets its own generated database constructor (the `actual` of the
// `expect object` below).
dependencies {
    add("kspAndroid", libs.room.compiler)
    add("kspIosArm64", libs.room.compiler)
    add("kspIosSimulatorArm64", libs.room.compiler)
}
