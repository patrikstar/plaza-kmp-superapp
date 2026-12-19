package io.github.patrikstar.plaza.core.datastore

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

/** Application Support: app data the user doesn't see in Files and that is backed up like the rest of the app. */
@OptIn(ExperimentalForeignApi::class)
public fun iosDataStoreDirectory(): DataStoreDirectory {
    val applicationSupport = NSFileManager.defaultManager.URLForDirectory(
        directory = NSApplicationSupportDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null,
    )
    val path = requireNotNull(applicationSupport?.path) { "No Application Support directory" }
    return DataStoreDirectory("$path/datastore")
}
