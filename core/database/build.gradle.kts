// Room plumbing shared by every database module (ADR-026): where database files live, the SQLite driver per platform
// and the builder defaults. Holds no database of its own: each feature's `database` module declares one.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: database modules extend RoomDatabase and get a RoomDatabase.Builder back.
            api(libs.room.runtime)
            implementation(libs.kotlinx.coroutines.core)
        }
        iosMain.dependencies {
            implementation(libs.sqlite.bundled)
        }
    }
}
