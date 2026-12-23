package io.github.patrikstar.plaza.feature.applock.data.di

import io.github.patrikstar.plaza.core.datastore.DataStoreDirectory
import io.github.patrikstar.plaza.core.datastore.ProtoBufSerializer
import io.github.patrikstar.plaza.core.datastore.deviceFileCipher
import io.github.patrikstar.plaza.core.datastore.encrypted
import io.github.patrikstar.plaza.core.datastore.protoDataStore
import io.github.patrikstar.plaza.feature.applock.data.DataStoreAppLockRepository
import io.github.patrikstar.plaza.feature.applock.data.StoredLock
import io.github.patrikstar.plaza.feature.applock.data.SystemClock
import io.github.patrikstar.plaza.feature.applock.domain.AppLockRepository
import io.github.patrikstar.plaza.feature.applock.domain.DeviceClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/** Needs a `DataStoreDirectory` from the assembler. One repository, so one DataStore on the file: a second would fail. */
public val appLockDataModule: Module = module {
    single<AppLockRepository> { create(::appLockRepository) }
    single<DeviceClock> { create(::deviceClock) }
}

private const val LOCK_FILE = "applock.pb"
private const val LOCK_KEY = "plaza.applock"

private fun appLockRepository(directory: DataStoreDirectory): AppLockRepository = DataStoreAppLockRepository(
    directory.protoDataStore(
        fileName = LOCK_FILE,
        serializer = ProtoBufSerializer(
            StoredLock.serializer(),
            StoredLock.Empty,
        ).encrypted(deviceFileCipher(LOCK_KEY)),
        // Lives as long as the app: DataStore runs its writes in it.
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
    ),
)

private fun deviceClock(): DeviceClock = SystemClock
