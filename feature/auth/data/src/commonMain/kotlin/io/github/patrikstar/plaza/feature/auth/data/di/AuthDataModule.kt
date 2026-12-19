package io.github.patrikstar.plaza.feature.auth.data.di

import androidx.datastore.core.DataStore
import io.github.patrikstar.plaza.core.datastore.DataStoreDirectory
import io.github.patrikstar.plaza.core.datastore.ProtoBufSerializer
import io.github.patrikstar.plaza.core.datastore.protoDataStore
import io.github.patrikstar.plaza.feature.auth.data.DemoAuthRepository
import io.github.patrikstar.plaza.feature.auth.data.StoredSession
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/**
 * Needs a `DataStoreDirectory` from the assembler. One repository, so one DataStore on the session file (a second
 * one would fail).
 */
public val authDataModule: Module = module {
    single<AuthRepository> { create(::authRepository) }
}

internal const val SESSION_FILE = "session.pb"

private fun authRepository(directory: DataStoreDirectory): AuthRepository = DemoAuthRepository(
    sessionStore = sessionStore(directory),
)

private fun sessionStore(directory: DataStoreDirectory): DataStore<StoredSession> = directory.protoDataStore(
    fileName = SESSION_FILE,
    serializer = ProtoBufSerializer(StoredSession.serializer(), defaultValue = StoredSession.SignedOut),
    // Lives as long as the app, like the repository: DataStore runs its writes in it.
    scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
)
