package io.github.patrikstar.plaza.core.database

/**
 * Where the app's database files live: an absolute path. Each assembler binds one, because only the platform knows
 * it (`Context.getDatabasePath` on Android, Application Support on iOS).
 */
public class DatabaseDirectory(public val path: String)
