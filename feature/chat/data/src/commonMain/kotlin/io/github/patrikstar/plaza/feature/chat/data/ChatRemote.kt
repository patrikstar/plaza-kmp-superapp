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
     * Success once the other side knows. Sending the same action again changes nothing more: the answer to the first try
     * may have been lost.
     */
    suspend fun send(action: OutgoingAction): Outcome<Unit>
}

/** What I did, for the other side. */
internal sealed interface OutgoingAction {
    val conversationId: String
    val messageId: String

    data class Message(
        override val conversationId: String,
        override val messageId: String,
        val text: String,
        val replyToId: String? = null,
    ) : OutgoingAction

    data class Edit(
        override val conversationId: String,
        override val messageId: String,
        val text: String,
    ) : OutgoingAction

    /** Also for a message the other side may never have got. */
    data class Delete(override val conversationId: String, override val messageId: String) : OutgoingAction

    /** My only reaction to the message from now on; `null`: none. */
    data class React(
        override val conversationId: String,
        override val messageId: String,
        val emoji: String?,
    ) : OutgoingAction
}

internal sealed interface ChatEvent {
    val conversationId: String

    data class MessageReceived(
        override val conversationId: String,
        val messageId: String,
        val senderId: String,
        val text: String,
        val replyToId: String? = null,
    ) : ChatEvent

    /** Their only reaction to the message from now on; `null`: none. */
    data class ReactionChanged(
        override val conversationId: String,
        val messageId: String,
        val senderId: String,
        val emoji: String?,
    ) : ChatEvent

    /** Everyone else in the conversation has read my messages up to [messageId]. */
    data class MessagesRead(override val conversationId: String, val messageId: String) : ChatEvent

    data class TypingChanged(
        override val conversationId: String,
        val senderId: String,
        val isTyping: Boolean,
    ) : ChatEvent
}
