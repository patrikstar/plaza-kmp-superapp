package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.feature.chat.contract.LiveSignal
import io.github.patrikstar.plaza.feature.chat.database.ChatDao
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch

/**
 * Keeps the connection that says when something changed on the server (ADR-035), and has [sync] fetch it. A lost
 * connection is opened again, and then everything missed is fetched, so nothing depends on a signal getting through.
 */
internal class LiveUpdates(
    private val server: ChatServer,
    private val sync: ChatSync,
    private val dao: ChatDao,
    private val typing: TypingPeople,
) {
    private val mutableIsConnected = MutableStateFlow(true)

    /** `true` until the first try fails: a start of the app isn't a lost connection. */
    val isConnected: StateFlow<Boolean> = mutableIsConnected.asStateFlow()

    /** Without a buffer: what is reported while nobody takes it is out of date at once. */
    private val typingReports = Channel<String>(Channel.RENDEZVOUS)

    fun reportTyping(conversationId: String) {
        typingReports.trySend(conversationId)
    }

    /** Never returns. */
    suspend fun run(userId: String) {
        var retryDelay = MIN_RETRY_DELAY
        try {
            while (true) {
                ignoringFailure {
                    // A request first: it renews an expired token, and works where WebSockets are blocked.
                    sync.syncAll(userId)
                    coroutineScope {
                        val typingEnds = TypingEnds(this)
                        server.listen(outgoing = typingSignals()) { signal ->
                            if (signal == LiveSignal.Connected) {
                                mutableIsConnected.value = true
                                retryDelay = MIN_RETRY_DELAY
                            }
                            receive(userId, signal, typingEnds)
                        }
                        typingEnds.cancel()
                    }
                }
                mutableIsConnected.value = false
                typing.clear()
                delay(retryDelay)
                retryDelay = minOf(retryDelay * 2, MAX_RETRY_DELAY)
            }
        } finally {
            mutableIsConnected.value = true
            typing.clear()
        }
    }

    private suspend fun receive(userId: String, signal: LiveSignal, typingEnds: TypingEnds) {
        when (signal) {
            LiveSignal.Connected -> sync.syncAll(userId)
            is LiveSignal.Changed -> sync.sync(userId, signal.conversationId, signal.version)
            is LiveSignal.Typing -> dao.participantIds(signal.conversationId).forEach { contactId ->
                typing.set(signal.conversationId, contactId, isTyping = true)
                typingEnds.schedule(signal.conversationId, contactId)
            }
        }
    }

    private fun typingSignals(): Flow<LiveSignal> = flow {
        for (conversationId in typingReports) {
            emit(LiveSignal.Typing(conversationId))
            delay(TYPING_REPORT_INTERVAL)
        }
    }

    /** Nobody says that they stopped writing: they just don't say any more that they do. */
    private inner class TypingEnds(private val scope: CoroutineScope) {
        private val byConversation = mutableMapOf<String, Job>()

        fun schedule(conversationId: String, contactId: String) {
            byConversation[conversationId]?.cancel()
            byConversation[conversationId] = scope.launch {
                delay(TYPING_SHOWN_FOR)
                typing.set(conversationId, contactId, isTyping = false)
            }
        }

        fun cancel() = byConversation.values.forEach { it.cancel() }
    }

    internal companion object {
        val MIN_RETRY_DELAY: Duration = 1.seconds
        val MAX_RETRY_DELAY: Duration = 15.seconds
        val TYPING_REPORT_INTERVAL: Duration = 3.seconds

        /** Longer than [TYPING_REPORT_INTERVAL], so it doesn't blink while they go on. */
        val TYPING_SHOWN_FOR: Duration = 5.seconds
    }
}
