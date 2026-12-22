package io.github.patrikstar.plaza.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.core.okio.OkioSerializer
import androidx.datastore.core.okio.OkioStorage
import kotlinx.coroutines.CoroutineScope
import okio.FileSystem
import okio.Path.Companion.toPath

/**
 * A [DataStore] of [fileName] in this directory. Create one per file for the life of the app (a Koin `single`):
 * DataStore refuses a second instance on the same file. A corrupted file is replaced by the default value: losing
 * preferences beats a crash on every start.
 */
public fun <T> DataStoreDirectory.protoDataStore(
    fileName: String,
    serializer: OkioSerializer<T>,
    scope: CoroutineScope,
    fileSystem: FileSystem = FileSystem.SYSTEM,
): DataStore<T> = DataStoreFactory.create(
    storage = OkioStorage(fileSystem = fileSystem, serializer = serializer) { "$path/$fileName".toPath() },
    corruptionHandler = ReplaceFileCorruptionHandler { serializer.defaultValue },
    scope = scope,
)
