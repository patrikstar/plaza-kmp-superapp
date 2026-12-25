package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.network.LiveConnection
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.core.network.networkCall
import io.github.patrikstar.plaza.feature.chat.contract.AddPersonRequest
import io.github.patrikstar.plaza.feature.chat.contract.ChangesResponse
import io.github.patrikstar.plaza.feature.chat.contract.ChatApi
import io.github.patrikstar.plaza.feature.chat.contract.ConversationResponse
import io.github.patrikstar.plaza.feature.chat.contract.ConversationsResponse
import io.github.patrikstar.plaza.feature.chat.contract.LiveSignal
import io.github.patrikstar.plaza.feature.chat.contract.MessageRequest
import io.github.patrikstar.plaza.feature.chat.contract.MessageResponse
import io.github.patrikstar.plaza.feature.chat.contract.ReactionRequest
import io.github.patrikstar.plaza.feature.chat.contract.ReadRequest
import io.ktor.client.call.body
import io.ktor.client.plugins.resources.delete
import io.ktor.client.plugins.resources.get
import io.ktor.client.plugins.resources.post
import io.ktor.client.plugins.resources.put
import io.ktor.client.request.setBody
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Chats on the server (ADR-035), as the signed-in user. */
internal interface ChatServer {
    suspend fun conversations(): Outcome<List<ConversationResponse>>

    suspend fun addPerson(email: String): Outcome<ConversationResponse>

    /** With the person of this user id. */
    suspend fun openConversation(personId: String): Outcome<ConversationResponse>

    suspend fun changes(conversationId: String, after: Long): Outcome<ChangesResponse>

    /**
     * Success once the server has it; for a message, as it is there. Sending the same action again changes nothing more:
     * the answer to the first try may have been lost.
     */
    suspend fun send(action: OutgoingAction): Outcome<MessageResponse?>

    /** Stays connected and returns, or throws, when the connection ends. [outgoing] is sent meanwhile. */
    suspend fun listen(outgoing: Flow<LiveSignal>, onSignal: suspend (LiveSignal) -> Unit)
}

/** What I did, for the server. */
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

    /** Also for a message the server may never have got. */
    data class Delete(override val conversationId: String, override val messageId: String) : OutgoingAction

    /** My only reaction to the message from now on; `null`: none. */
    data class React(
        override val conversationId: String,
        override val messageId: String,
        val emoji: String?,
    ) : OutgoingAction

    /** I have read everything up to [messageId], sent at [sentAt]. */
    data class Read(
        override val conversationId: String,
        override val messageId: String,
        val sentAt: Long,
    ) : OutgoingAction
}

internal class KtorChatServer(
    private val client: ServerClient,
    private val live: LiveConnection,
) : ChatServer {
    private val http get() = client.http

    override suspend fun conversations(): Outcome<List<ConversationResponse>> =
        networkCall { http.get(ChatApi.Conversations()).body<ConversationsResponse>().conversations }

    override suspend fun addPerson(email: String): Outcome<ConversationResponse> =
        networkCall { http.post(ChatApi.Conversations()) { setBody(AddPersonRequest(email)) }.body() }

    override suspend fun openConversation(personId: String): Outcome<ConversationResponse> =
        networkCall { http.post(ChatApi.PersonConversation(personId)).body() }

    override suspend fun changes(conversationId: String, after: Long): Outcome<ChangesResponse> =
        networkCall { http.get(ChatApi.Conversation.Changes(ChatApi.Conversation(conversationId), after)).body() }

    override suspend fun send(action: OutgoingAction): Outcome<MessageResponse?> {
        val conversation = ChatApi.Conversation(action.conversationId)
        val message = ChatApi.Conversation.Message(conversation, action.messageId)
        return when (action) {
            is OutgoingAction.Message -> put(message, MessageRequest(action.text, action.replyToId))
            is OutgoingAction.Edit -> put(message, MessageRequest(action.text))
            is OutgoingAction.Delete -> networkCall {
                http.delete(message)
                null
            }
            is OutgoingAction.React -> networkCall {
                http.put(ChatApi.Conversation.Message.Reaction(message)) { setBody(ReactionRequest(action.emoji)) }
                null
            }
            is OutgoingAction.Read -> networkCall {
                http.put(ChatApi.Conversation.Read(conversation)) { setBody(ReadRequest(action.sentAt)) }
                null
            }
        }
    }

    private suspend fun put(message: ChatApi.Conversation.Message, request: MessageRequest) =
        networkCall { http.put(message) { setBody(request) }.body<MessageResponse>() }

    override suspend fun listen(outgoing: Flow<LiveSignal>, onSignal: suspend (LiveSignal) -> Unit) =
        live.listen(outgoing.map { it.encode() }) { frame -> LiveSignal.decode(frame)?.let { onSignal(it) } }
}
