package io.github.patrikstar.plaza.feature.chat.data.di

import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.feature.banking.api.IncomingPayments
import io.github.patrikstar.plaza.feature.banking.api.ReferencedPaymentsSource
import io.github.patrikstar.plaza.feature.chat.data.ChatBackground
import io.github.patrikstar.plaza.feature.chat.data.ChatServer
import io.github.patrikstar.plaza.feature.chat.data.ChatSync
import io.github.patrikstar.plaza.feature.chat.data.KtorChatServer
import io.github.patrikstar.plaza.feature.chat.data.LiveUpdates
import io.github.patrikstar.plaza.feature.chat.data.MoneyCards
import io.github.patrikstar.plaza.feature.chat.data.OutboxSender
import io.github.patrikstar.plaza.feature.chat.data.RoomChatRepository
import io.github.patrikstar.plaza.feature.chat.data.TypingPeople
import io.github.patrikstar.plaza.feature.chat.database.ChatDao
import io.github.patrikstar.plaza.feature.chat.domain.ChatRepository
import kotlin.time.Clock
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.datetime.TimeZoneContext
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

/**
 * Needs `ChatDao` and `DatabaseTransactions` from the app database (`app:database`, ADR-027), `ServerClient` and
 * `CurrentUser` from Auth, and Banking's `ReferencedPaymentsSource` and `IncomingPayments`. [ChatBackground] starts with
 * the app: messages left in the outbox go out, and new ones come in, without opening Chat.
 */
public val chatDataModule: Module = module {
    single<TypingPeople>()
    single<ChatServer> { create(::chatServer) }
    single<ChatSync>()
    single<LiveUpdates>()
    single<ChatRepository> { create(::roomChatRepository) }
    single<ChatBackground>(createdAtStart = true) { create(::chatBackground) }
}

private fun chatServer(client: ServerClient): ChatServer = KtorChatServer(client)

/** The device's time zone is read on every use: it changes when the user travels. */
private fun roomChatRepository(
    dao: ChatDao,
    transactions: DatabaseTransactions,
    typing: TypingPeople,
    server: ChatServer,
    sync: ChatSync,
    live: LiveUpdates,
    currentUser: CurrentUser,
): ChatRepository = RoomChatRepository(
    dao = dao,
    transactions = transactions,
    typing = typing,
    server = server,
    sync = sync,
    live = live,
    currentUser = currentUser,
    clock = Clock.System,
    timeZone = { TimeZoneContext.System.currentTimeZone() },
    newId = ::randomId,
)

private fun chatBackground(
    dao: ChatDao,
    transactions: DatabaseTransactions,
    server: ChatServer,
    live: LiveUpdates,
    currentUser: CurrentUser,
    payments: ReferencedPaymentsSource,
    incoming: IncomingPayments,
): ChatBackground = ChatBackground(
    currentUser = currentUser,
    outbox = OutboxSender(dao, transactions, server, live.isConnected, currentUser),
    live = live,
    moneyCards = MoneyCards(payments, incoming, dao, transactions, Clock.System),
).apply { start(appLongScope()) }

/** Never cancelled: lives as long as the app, on a background dispatcher. */
private fun appLongScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/** Random UUIDs (ADR-027): made offline, and the server keeps them. */
private fun randomId(): String = Uuid.random().toString()
