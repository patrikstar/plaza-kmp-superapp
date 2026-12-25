package io.github.patrikstar.plaza.server.chat

import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.PersonTransferListener
import io.github.patrikstar.plaza.server.common.UserDirectory
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.pingPeriod
import io.ktor.server.websocket.timeout
import java.time.Clock
import kotlin.time.Duration.Companion.seconds
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.ktor.ext.get
import org.koin.plugin.module.dsl.create

/**
 * Needs a [Database] and [LiveConnections] from the assembler, [UserDirectory] and [Clock] from `server:auth`. Whoever
 * moves money between people gets the [PersonTransferListener].
 */
val chatModule: Module = module {
    single<ChatStore> { create(::chatStore) }
    single<ChatService> { create(::chatService) }
    single<PersonTransferListener> { create(::transferListener) }
}

/** The routes of chats. Needs [chatLimit] installed. */
fun Application.chatFeature() {
    install(WebSockets) {
        // Finds out about a phone that is gone without saying so, and keeps proxies from closing a quiet connection.
        pingPeriod = PING_PERIOD
        timeout = PING_PERIOD
        maxFrameSize = MAX_SIGNAL_BYTES
    }
    val service = get<ChatService>()
    val live = get<LiveConnections>()
    routing { chatRoutes(service, live) }
}

private fun chatStore(database: Database) = ChatStore(database)

private fun chatService(store: ChatStore, users: UserDirectory, live: LiveConnections, clock: Clock) =
    ChatService(store, users, live, clock)

private fun transferListener(chat: ChatService): PersonTransferListener = chat

private val PING_PERIOD = 20.seconds

/** Signals are small; an app has nothing bigger to say here. */
private const val MAX_SIGNAL_BYTES = 4_096L
