package io.github.patrikstar.plaza.core.database

import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

/**
 * A builder for the database file [fileName] in this directory. [factory] is the database's generated constructor
 * (`XxxDatabaseConstructor::initialize`): no reflection, which Kotlin/Native doesn't have.
 *
 * Build it once per file for the life of the app (a Koin `single`), with [buildPlazaDatabase].
 */
public expect inline fun <reified T : RoomDatabase> DatabaseDirectory.databaseBuilder(
    fileName: String,
    noinline factory: () -> T,
): RoomDatabase.Builder<T>

/** The SQLite this platform's app uses (ADR-026): Android's own on Android, one compiled into the app on iOS. */
public expect fun platformSQLiteDriver(): SQLiteDriver

/**
 * Builds with the app's defaults: [driver], and queries off the main thread on `Dispatchers.IO`. Migrations are
 * added by the caller before this; there is no destructive fallback, so a missing migration fails loudly in
 * development instead of wiping a user's data.
 */
public fun <T : RoomDatabase> RoomDatabase.Builder<T>.buildPlazaDatabase(
    driver: SQLiteDriver = platformSQLiteDriver(),
): T = setDriver(driver)
    .setQueryCoroutineContext(Dispatchers.IO)
    .build()
