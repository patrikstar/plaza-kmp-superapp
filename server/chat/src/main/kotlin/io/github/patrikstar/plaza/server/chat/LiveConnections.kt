package io.github.patrikstar.plaza.server.chat

import io.github.patrikstar.plaza.feature.chat.contract.LiveSignal
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel

/**
 * The apps that are connected right now, by user: one person can have several. In this process's memory, which is all
 * there is while one server runs; a second one would have to pass signals on (ADR-035).
 */
internal class LiveConnections {
    private val byUser = ConcurrentHashMap<UUID, Set<Channel<LiveSignal>>>()

    /** Gives [block] what is sent to [userId] from now on. The channel closes when the app reads too slowly. */
    suspend fun connect(userId: UUID, block: suspend (ReceiveChannel<LiveSignal>) -> Unit) {
        val signals = Channel<LiveSignal>(CAPACITY)
        byUser.merge(userId, setOf(signals)) { old, new -> old + new }
        try {
            block(signals)
        } finally {
            byUser.computeIfPresent(userId) { _, all -> (all - signals).ifEmpty { null } }
        }
    }

    /** Never waits for a slow app: it is disconnected instead, and asks for everything it missed when it returns. */
    fun send(userId: UUID, signal: LiveSignal) {
        byUser[userId].orEmpty().forEach { signals ->
            if (signals.trySend(signal).isFailure) signals.close()
        }
    }

    private companion object {
        const val CAPACITY = 64
    }
}
