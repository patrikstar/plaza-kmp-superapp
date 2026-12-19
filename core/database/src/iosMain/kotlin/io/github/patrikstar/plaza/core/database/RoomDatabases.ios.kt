package io.github.patrikstar.plaza.core.database

import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver

public actual inline fun <reified T : RoomDatabase> DatabaseDirectory.databaseBuilder(
    fileName: String,
    noinline factory: () -> T,
): RoomDatabase.Builder<T> = Room.databaseBuilder(name = "$path/$fileName", factory = factory)

/** SQLite compiled into the app: no `-lsqlite3` linker flag in either Xcode project, the same version everywhere. */
public actual fun platformSQLiteDriver(): SQLiteDriver = BundledSQLiteDriver()
