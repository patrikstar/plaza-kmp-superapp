// The tables of tickets in the app database (ADR-027, ADR-056): the entities and the DAO. The `@Database` that lists it is
// `app:database`, where Room's processor generates the DAO. Seen only by `feature:tickets:data` and the assemblers.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: the data module calls the DAO (Flow, Room annotations) and uses core:database's transactions.
            api(projects.core.database)
            api(libs.kotlinx.coroutines.core)
        }
    }
}
