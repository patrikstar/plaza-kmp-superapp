package io.github.patrikstar.plaza.feature.tickets.data.di

import io.github.patrikstar.plaza.core.common.time.Now
import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.core.datastore.DataStoreDirectory
import io.github.patrikstar.plaza.core.datastore.ProtoBufSerializer
import io.github.patrikstar.plaza.core.datastore.protoDataStore
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.LiveConnection
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.feature.tickets.data.DataStoreLastTicketKind
import io.github.patrikstar.plaza.feature.tickets.data.KtorTicketsServer
import io.github.patrikstar.plaza.feature.tickets.data.ServerTicketsRepository
import io.github.patrikstar.plaza.feature.tickets.data.StoredTicketKind
import io.github.patrikstar.plaza.feature.tickets.data.TicketsBackground
import io.github.patrikstar.plaza.feature.tickets.data.TicketsServer
import io.github.patrikstar.plaza.feature.tickets.database.TicketsDao
import io.github.patrikstar.plaza.feature.tickets.domain.LastTicketKind
import io.github.patrikstar.plaza.feature.tickets.domain.TicketsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

/**
 * Needs `TicketsDao` and `DatabaseTransactions` from the app database (`app:database`, ADR-027), `ServerClient`,
 * `LiveConnection` and `CurrentUser` from Auth, `Now` from the app graph, and `DataStoreDirectory` from the assembler. [TicketsBackground] starts with the app: a ticket
 * bought on another device has to be here before the connection is gone.
 */
public val ticketsDataModule: Module = module {
    single<TicketsServer> { create(::ticketsServer) }
    single<ServerTicketsRepository> { create(::ticketsRepository) } bind TicketsRepository::class
    single<LastTicketKind> { create(::lastTicketKind) }
    single<TicketsBackground>(createdAtStart = true) { create(::ticketsBackground) }
}

internal const val TICKETS_FILE = "tickets.pb"

private fun lastTicketKind(directory: DataStoreDirectory): LastTicketKind = DataStoreLastTicketKind(
    directory.protoDataStore(
        fileName = TICKETS_FILE,
        serializer = ProtoBufSerializer(StoredTicketKind.serializer(), defaultValue = StoredTicketKind()),
        // Lives as long as the app: DataStore runs its writes in it.
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
    ),
)

private fun ticketsServer(client: ServerClient, live: LiveConnection): TicketsServer = KtorTicketsServer(client, live)

private fun ticketsRepository(
    server: TicketsServer,
    dao: TicketsDao,
    transactions: DatabaseTransactions,
    currentUser: CurrentUser,
    now: Now,
): ServerTicketsRepository = ServerTicketsRepository(server, dao, transactions, currentUser, now)

/** Never cancelled: lives as long as the app, on a background dispatcher. */
private fun ticketsBackground(currentUser: CurrentUser, repository: ServerTicketsRepository): TicketsBackground =
    TicketsBackground(currentUser, repository)
        .apply { start(CoroutineScope(SupervisorJob() + Dispatchers.Default)) }
