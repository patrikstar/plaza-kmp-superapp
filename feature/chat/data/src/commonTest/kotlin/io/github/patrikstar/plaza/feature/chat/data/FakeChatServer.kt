package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.chat.contract.ChangesResponse
import io.github.patrikstar.plaza.feature.chat.contract.ConversationResponse
import io.github.patrikstar.plaza.feature.chat.contract.LiveSignal
import io.github.patrikstar.plaza.feature.chat.contract.MessageResponse
import io.github.patrikstar.plaza.feature.chat.contract.PersonResponse
import io.github.patrikstar.plaza.feature.chat.contract.ReactionResponse
import io.github.patrikstar.plaza.feature.chat.domain.ChatErrorCodes
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * Keeps conversations and versions like the real one (`server/chat`), as far as the app can tell. What the other person
 * does is called on it directly.
 */
internal class FakeChatServer(private val clock: FakeClock) : ChatServer {
    val actions = mutableListOf<OutgoingAction>()
    val sent: List<OutgoingAction.Message> get() = actions.filterIsInstance<OutgoingAction.Message>()

    /** Refuses an action, or (offline) all of them. */
    var errorFor: (OutgoingAction) -> AppError? = { null }

    /** The server takes the action, but its answer gets lost. */
    var losesAnswers = false
    var pageSize = 100
    var changesRequests = 0

    /** Called while a request is on its way. */
    var onRequest: suspend () -> Unit = {}

    private val conversations = mutableMapOf<String, ConversationResponse>()
    private val messages = mutableMapOf<String, List<MessageResponse>>()

    fun addConversation(person: PersonResponse): String {
        val id = "${person.id}-chat"
        conversations.getOrPut(id) { ConversationResponse(id, person, 0, 0, 0) }
        return id
    }

    fun deleteConversation(id: String) {
        conversations -= id
    }

    fun messages(conversationId: String) = messages[conversationId].orEmpty()

    /** [senderId] sends a message, or changes one. */
    fun put(conversationId: String, senderId: String, messageId: String, text: String, replyToId: String? = null) =
        change(conversationId, messageId) { old, version ->
            old?.copy(text = text, isEdited = true, version = version)
                ?: MessageResponse(messageId, senderId, text, nextSentAt(conversationId), version, replyToId)
        }

    /** Transfers on the server made a transfer, and put the message about it here. */
    fun putTransfer(conversationId: String, senderId: String, messageId: String, transferId: String) =
        change(conversationId, messageId) { _, version ->
            val sentAt = nextSentAt(conversationId)
            MessageResponse(messageId, senderId, text = "", sentAt, version, transferId = transferId)
        }

    fun delete(conversationId: String, messageId: String) = change(conversationId, messageId) { old, version ->
        old?.copy(text = "", isDeleted = true, reactions = emptyList(), version = version)
    }

    fun react(conversationId: String, userId: String, messageId: String, emoji: String?) =
        change(conversationId, messageId) { old, version ->
            val others = old?.reactions.orEmpty().filter { it.userId != userId }
            old?.copy(
                reactions = others + listOfNotNull(
                    emoji?.let {
                        ReactionResponse(userId, it)
                    },
                ),
                version = version,
            )
        }

    fun readByThem(conversationId: String) {
        val conversation = conversations.getValue(conversationId)
        conversations[conversationId] = conversation.copy(
            version = conversation.version + 1,
            theirReadUpTo = messages(conversationId).maxOf { it.sentAt },
        )
    }

    fun readByMe(conversationId: String, upTo: Long) {
        val conversation = conversations.getValue(conversationId)
        conversations[conversationId] = conversation.copy(version = conversation.version + 1, myReadUpTo = upTo)
    }

    fun conversation(id: String): ConversationResponse = conversations.getValue(id)

    private fun change(
        conversationId: String,
        messageId: String,
        block: (MessageResponse?, version: Long) -> MessageResponse?,
    ): MessageResponse? {
        val conversation = conversations.getValue(conversationId)
        val version = conversation.version + 1
        val changed = block(messages(conversationId).firstOrNull { it.id == messageId }, version) ?: return null
        conversations[conversationId] = conversation.copy(version = version)
        messages[conversationId] = messages(conversationId).filter { it.id != messageId } + changed
        return changed
    }

    private fun nextSentAt(conversationId: String) =
        maxOf(clock.now().toEpochMilliseconds(), (messages(conversationId).maxOfOrNull { it.sentAt } ?: 0) + 1)

    override suspend fun conversations(): Outcome<List<ConversationResponse>> {
        val answer = conversations.values.toList()
        onRequest()
        return Outcome.Success(answer)
    }

    var openRequests = 0
        private set

    override suspend fun addPerson(email: String): Outcome<ConversationResponse> {
        val person = listOf(DANYLO, MARTA).firstOrNull { it.email == email }
            ?: return Outcome.Failure(AppError(ChatErrorCodes.PERSON_NOT_FOUND))
        return Outcome.Success(conversations.getValue(addConversation(person)))
    }

    override suspend fun openConversation(personId: String): Outcome<ConversationResponse> {
        openRequests++
        val person = listOf(DANYLO, MARTA).firstOrNull { it.id == personId }
            ?: return Outcome.Failure(AppError(ChatErrorCodes.PERSON_NOT_FOUND))
        return Outcome.Success(conversations.getValue(addConversation(person.copy(email = null))))
    }

    override suspend fun changes(conversationId: String, after: Long): Outcome<ChangesResponse> {
        changesRequests++
        val conversation = conversations[conversationId]
            ?: return Outcome.Failure(AppError(CommonErrorCodes.NOT_FOUND))
        val changed = messages(conversationId).filter { it.version > after }.sortedBy { it.version }
        onRequest()
        return Outcome.Success(ChangesResponse(conversation, changed.take(pageSize), changed.size > pageSize))
    }

    override suspend fun send(action: OutgoingAction): Outcome<MessageResponse?> {
        actions += action
        errorFor(action)?.let { return Outcome.Failure(it) }
        val id = action.conversationId
        val message = when (action) {
            is OutgoingAction.Message -> {
                val old = messages(id).firstOrNull { it.id == action.messageId && it.text == action.text }
                old ?: put(id, ME, action.messageId, action.text, action.replyToId)
            }
            is OutgoingAction.Edit -> put(id, ME, action.messageId, action.text)
            is OutgoingAction.Delete -> delete(id, action.messageId)
            is OutgoingAction.React -> react(id, ME, action.messageId, action.emoji)
            is OutgoingAction.Read -> readByMe(id, action.sentAt).let { null }
        }
        return if (losesAnswers) Outcome.Failure(offline) else Outcome.Success(message)
    }

    /** One connection at a time: closing it with an exception is a lost connection. */
    var connection = Channel<LiveSignal>(Channel.UNLIMITED)
    val heard = mutableListOf<LiveSignal>()
    val openedConnections = MutableStateFlow(0)

    override suspend fun listen(outgoing: Flow<LiveSignal>, onSignal: suspend (LiveSignal) -> Unit) = coroutineScope {
        val sending = launch { outgoing.collect { heard += it } }
        openedConnections.value++
        for (signal in connection) onSignal(signal)
        sending.cancel()
    }

    companion object {
        const val ME = "me-id"
        val DANYLO = PersonResponse("danylo", "Danylo Koval", "danylo@example.com")
        val MARTA = PersonResponse("marta", "Marta Shevchenko", "marta@example.com")
    }
}
