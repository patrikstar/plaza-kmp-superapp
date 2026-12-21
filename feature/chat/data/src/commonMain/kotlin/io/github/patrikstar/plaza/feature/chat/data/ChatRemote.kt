package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * The other side of every conversation (ADR-031): what a WebSocket to the server will be (M6), and [SimulatedPeople]
 * until then. The rest of the data layer knows only this, so replacing it changes no table, repository or screen.
 */
internal interface ChatRemote {
    val isConnected: StateFlow<Boolean>

    /** For one collector. Nothing is lost while it is busy; an event may come twice. */
    val events: Flow<ChatEvent>

    /**
     * Success once the other side has the message. Sending the same [OutgoingMessage.id] again delivers it once: the
     * answer to the first try may have been lost.
     */
    suspend fun send(message: OutgoingMessage): Outcome<Unit>
}

internal data class OutgoingMessage(
    val id: String,
    val conversationId: String,
    val text: String,
)

internal sealed interface ChatEvent {
    val conversationId: String

    data class MessageReceived(
        override val conversationId: String,
        val messageId: String,
        val senderId: String,
        val text: String,
    ) : ChatEvent

    /** Everyone else in the conversation has read my messages up to [messageId]. */
    data class MessagesRead(override val conversationId: String, val messageId: String) : ChatEvent

    data class TypingChanged(
        override val conversationId: String,
        val senderId: String,
        val isTyping: Boolean,
    ) : ChatEvent
}
