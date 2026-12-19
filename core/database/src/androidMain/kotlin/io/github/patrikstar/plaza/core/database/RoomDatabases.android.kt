package io.github.patrikstar.plaza.core.database

import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.AndroidSQLiteDriver

public actual inline fun <reified T : RoomDatabase> DatabaseDirectory.databaseBuilder(
    fileName: String,
    noinline factory: () -> T,
): RoomDatabase.Builder<T> = Room.databaseBuilder(name = "$path/$fileName", factory = factory)

/**
 * The SQLite in Android itself: nothing added to the APK. Its version varies by device, which the plain SQL Room
 * generates doesn't mind. It also keeps the bundled driver's Android build out of host tests, where the desktop
 * build runs instead.
 */
public actual fun platformSQLiteDriver(): SQLiteDriver = AndroidSQLiteDriver()
