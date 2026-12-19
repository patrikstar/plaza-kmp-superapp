package io.github.patrikstar.plaza.core.datastore

/**
 * Where the app's DataStore files live: an absolute path. Each assembler binds one, because only the platform knows
 * it (`Context.filesDir` on Android, Application Support on iOS).
 */
public class DataStoreDirectory(public val path: String)
