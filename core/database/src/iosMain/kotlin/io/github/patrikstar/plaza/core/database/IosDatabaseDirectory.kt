package io.github.patrikstar.plaza.core.database

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

/** Application Support, next to the DataStore files: app data the user doesn't see in Files, backed up with the app. */
@OptIn(ExperimentalForeignApi::class)
public fun iosDatabaseDirectory(): DatabaseDirectory {
    val applicationSupport = NSFileManager.defaultManager.URLForDirectory(
        directory = NSApplicationSupportDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null,
    )
    val path = requireNotNull(applicationSupport?.path) { "No Application Support directory" }
    val directory = "$path/databases"
    // SQLite creates the file, not the folders above it.
    NSFileManager.defaultManager.createDirectoryAtPath(
        path = directory,
        withIntermediateDirectories = true,
        attributes = null,
        error = null,
    )
    return DatabaseDirectory(directory)
}
