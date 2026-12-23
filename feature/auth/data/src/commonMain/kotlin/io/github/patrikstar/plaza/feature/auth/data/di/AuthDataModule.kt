package io.github.patrikstar.plaza.feature.auth.data.di

import io.github.patrikstar.plaza.core.common.AppInfo
import io.github.patrikstar.plaza.core.datastore.DataStoreDirectory
import io.github.patrikstar.plaza.core.datastore.ProtoBufSerializer
import io.github.patrikstar.plaza.core.datastore.deviceFileCipher
import io.github.patrikstar.plaza.core.datastore.encrypted
import io.github.patrikstar.plaza.core.datastore.protoDataStore
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.DemoServer
import io.github.patrikstar.plaza.core.network.LiveConnection
import io.github.patrikstar.plaza.core.network.LiveSocket
import io.github.patrikstar.plaza.core.network.ServerAddress
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.core.network.SharedLiveConnection
import io.github.patrikstar.plaza.core.network.liveSocket
import io.github.patrikstar.plaza.core.network.serverHttpClient
import io.github.patrikstar.plaza.core.network.signedInServerClient
import io.github.patrikstar.plaza.feature.auth.api.ResidenceSource
import io.github.patrikstar.plaza.feature.auth.api.SignedInUserSource
import io.github.patrikstar.plaza.feature.auth.data.AuthServer
import io.github.patrikstar.plaza.feature.auth.data.ServerAuthRepository
import io.github.patrikstar.plaza.feature.auth.data.ServerProfileRepository
import io.github.patrikstar.plaza.feature.auth.data.SessionStore
import io.github.patrikstar.plaza.feature.auth.data.StoredSession
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.domain.DemoData
import io.github.patrikstar.plaza.feature.auth.domain.LocalUserData
import io.github.patrikstar.plaza.feature.auth.domain.ProfileRepository
import io.ktor.client.engine.HttpClientEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.core.module.Module
import org.koin.dsl.binds
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/**
 * Needs `AppInfo`, `DataStoreDirectory` and `ServerAddress` from the assembler, the HTTP engine from `networkModule` and
 * [LocalUserData], [DemoServer] and [DemoData] from the app graph. Gives every feature the [ServerClient], the server as the signed-in user, its
 * [LiveConnection] and the [CurrentUser], and other features the [SignedInUserSource] and
 * the [ResidenceSource].
 */
public val authDataModule: Module = module {
    single<AuthServer> { create(::authServer) }
    // One, so one DataStore on the session file: a second one would fail.
    single<SessionStore> { create(::sessionStore) } binds
        arrayOf(CurrentUser::class, SignedInUserSource::class, ResidenceSource::class)
    single<ServerClient> { create(::serverClient) }
    single<LiveConnection>(createdAtStart = true) { create(::liveConnection) }
    single<AuthRepository> { create(::authRepository) }
    single<ProfileRepository> { create(::profileRepository) }
}

internal const val SESSION_FILE = "session.pb"
private const val SESSION_KEY = "plaza.session"

private fun authServer(engine: HttpClientEngine, address: ServerAddress): AuthServer =
    AuthServer(serverHttpClient(engine, address))

private fun sessionStore(directory: DataStoreDirectory, server: AuthServer): SessionStore = SessionStore(
    file = directory.protoDataStore(
        fileName = SESSION_FILE,
        serializer = ProtoBufSerializer(StoredSession.serializer(), StoredSession.SignedOut)
            .encrypted(deviceFileCipher(SESSION_KEY)),
        // Lives as long as the app: DataStore runs its writes in it.
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
    ),
    server = server,
)

/** During a demo everybody's requests go to [demo] (ADR-040). */
private fun serverClient(
    engine: HttpClientEngine,
    address: ServerAddress,
    store: SessionStore,
    demo: DemoServer,
): ServerClient {
    val demoClient = serverHttpClient(demo.engine, address)
    return signedInServerClient(engine, address, store, demo = { demoClient.takeIf { store.isDemo } })
}

/** Never cancelled: lives as long as the app. */
private fun liveConnection(client: ServerClient, store: SessionStore, demo: DemoServer): LiveConnection {
    val server = client.liveSocket()
    val socket = LiveSocket { outgoing, onFrame ->
        (if (store.isDemo) demo.live else server).open(outgoing, onFrame)
    }
    return SharedLiveConnection(socket, store).also { connection ->
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch { connection.run() }
    }
}

private fun authRepository(
    server: AuthServer,
    client: ServerClient,
    store: SessionStore,
    localData: LocalUserData,
    demoServer: DemoServer,
    demoData: DemoData,
    appInfo: AppInfo,
): AuthRepository =
    ServerAuthRepository(server, client, store, localData, demoServer, demoData, deviceName = appInfo.deviceName)

private fun profileRepository(client: ServerClient, store: SessionStore): ProfileRepository =
    ServerProfileRepository(client, store)
