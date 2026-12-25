package io.github.patrikstar.plaza.server.chat

import io.github.patrikstar.plaza.feature.chat.contract.ChangesResponse
import io.github.patrikstar.plaza.feature.chat.contract.ChatApiErrorCodes
import io.github.patrikstar.plaza.feature.chat.contract.ChatRules
import io.github.patrikstar.plaza.feature.chat.contract.ConversationResponse
import io.github.patrikstar.plaza.feature.chat.contract.ConversationsResponse
import io.github.patrikstar.plaza.feature.chat.contract.LiveSignal
import io.github.patrikstar.plaza.feature.chat.contract.MessageRequest
import io.github.patrikstar.plaza.feature.chat.contract.MessageResponse
import io.github.patrikstar.plaza.feature.chat.contract.PersonResponse
import io.github.patrikstar.plaza.feature.chat.contract.ReactionResponse
import io.github.patrikstar.plaza.server.common.ApiException
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.PersonTransferListener
import io.github.patrikstar.plaza.server.common.User
import io.github.patrikstar.plaza.server.common.UserDirectory
import io.github.patrikstar.plaza.server.common.notFound
import io.github.patrikstar.plaza.server.common.parseUuid
import io.github.patrikstar.plaza.server.common.uuid
import io.github.patrikstar.plaza.server.common.validationFailed
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.FieldError
import io.github.patrikstar.plaza.shared.contract.ValidationCodes
import io.ktor.http.HttpStatusCode
import java.time.Clock
import java.util.UUID

/**
 * Conversations between two accounts (ADR-035). Every change takes the conversation's next version while the
 * conversation is locked, so versions have no gaps, and an app that has seen version 5 misses nothing by asking for what
 * came after 5.
 *
 * Every write can be repeated: an app that never got the answer sends it again.
 *
 * A message can also be a transfer (ADR-047). Only the server writes those, and only the transfer's id: what it is worth
 * and how it stands belongs to transfers.
 */
internal class ChatService(
    private val store: ChatStore,
    private val users: UserDirectory,
    private val live: LiveConnections,
    private val clock: Clock,
) : PersonTransferListener {
    suspend fun conversations(userId: UUID): ConversationsResponse {
        val conversations = store.transaction { listedConversations(userId) }
        val people = users.find(conversations.map { it.other(userId).userId })
        // Without a person: their account was deleted a moment ago, and the conversation goes with it.
        return ConversationsResponse(
            conversations.mapNotNull { conversation ->
                people[conversation.other(userId).userId]?.let { conversation.toResponse(userId, it) }
            },
        )
    }

    /** The other person learns about it from the first message, not from being added. */
    suspend fun addPerson(userId: UUID, email: String): ConversationResponse {
        val person = users.findByEmail(email) ?: throw personNotFound()
        return conversationWith(userId, person) { conversationId -> rememberEmail(conversationId, userId) }
    }

    /** With somebody met elsewhere in Plaza: neither learns the other's email (ADR-050). */
    suspend fun openConversation(userId: UUID, personId: String): ConversationResponse {
        val id = uuid(personId)
        val person = users.find(listOf(id))[id] ?: throw personNotFound()
        return conversationWith(userId, person)
    }

    private suspend fun conversationWith(
        userId: UUID,
        person: User,
        onOpened: ChatRecords.(conversationId: UUID) -> Unit = {},
    ): ConversationResponse {
        if (person.id == userId) {
            throw ApiException(HttpStatusCode.Conflict, ChatApiErrorCodes.PERSON_IS_ME, "This is the caller")
        }
        val conversation = store.transaction {
            val id = conversationBetween(userId, person.id)
            list(id, userId)
            onOpened(id)
            requireConversation(findConversation(id, userId))
        }
        return conversation.toResponse(userId, person)
    }

    suspend fun changes(userId: UUID, conversationId: String, after: Long): ChangesResponse {
        val (conversation, found, reactions) = store.transaction {
            // First: a change made in between is then sent again next time, not skipped.
            val conversation = requireConversation(findConversation(uuid(conversationId), userId))
            val found = messagesAfter(conversation.id, after, limit = PAGE_SIZE + 1)
            Triple(conversation, found, reactions(found.map { it.id }))
        }
        val personId = conversation.other(userId).userId
        val person = users.find(listOf(personId))[personId] ?: throw conversationNotFound()
        val byMessage = reactions.groupBy { it.messageId }
        return ChangesResponse(
            conversation = conversation.toResponse(userId, person),
            messages = found.take(PAGE_SIZE).map { it.toResponse(byMessage[it.id].orEmpty()) },
            hasMore = found.size > PAGE_SIZE,
        )
    }

    /** Sends a message; one that is there already gets the new text instead, unless it was deleted. */
    suspend fun putMessage(
        userId: UUID,
        conversationId: String,
        messageId: String,
        request: MessageRequest,
    ): MessageResponse {
        val id = uuid(messageId)
        val text = validText(request.text)
        val replyToId = request.replyToId?.let(::uuid)
        return change(userId, conversationId) { conversation, version ->
            val existing = findMessage(id)?.also { requireMine(it, userId, conversation) }
            val saved = when {
                existing == null -> MessageRecord(
                    id = id,
                    conversationId = conversation.id,
                    senderId = userId,
                    text = text,
                    sentAt = nextSentAt(conversation.id),
                    version = version,
                    replyToId = replyToId,
                ).also {
                    if (!addMessage(it)) throw messageTaken()
                    conversation.members.forEach { member -> list(conversation.id, member.userId) }
                }
                existing.isDeleted || existing.text == text -> existing
                existing.transferId != null -> throw messageTaken()
                else -> existing.copy(text = text, isEdited = true, version = version).also(::updateMessage)
            }
            Change(isMade = saved !== existing, saved.toResponse(reactions(listOf(id))))
        }
    }

    /** Nothing to do for a message that never got here: it was deleted before it was sent. */
    suspend fun deleteMessage(userId: UUID, conversationId: String, messageId: String) =
        change(userId, conversationId) { conversation, version ->
            val message = findMessage(uuid(messageId))?.also { requireMine(it, userId, conversation) }
            if (message == null || message.isDeleted) return@change Change(isMade = false, Unit)
            // The money has moved, whatever happens to the message.
            if (message.transferId != null) throw messageTaken()
            updateMessage(message.copy(text = "", isDeleted = true, version = version))
            deleteReactions(message.id)
            Change(isMade = true, Unit)
        }

    suspend fun react(userId: UUID, conversationId: String, messageId: String, emoji: String?) {
        if (emoji != null) requireValid("emoji", emoji, ChatRules.MAX_EMOJI_LENGTH)
        change(userId, conversationId) { conversation, version ->
            val message = findMessage(uuid(messageId))?.takeIf { it.conversationId == conversation.id }
                ?: throw notFound("This message")
            val current = reactions(listOf(message.id)).firstOrNull { it.userId == userId }?.emoji
            if (message.isDeleted || current == emoji) return@change Change(isMade = false, Unit)
            if (emoji == null) {
                deleteReaction(message.id, userId)
            } else {
                putReaction(ReactionRecord(message.id, userId, emoji))
            }
            updateMessage(message.copy(version = version))
            Change(isMade = true, Unit)
        }
    }

    suspend fun markRead(userId: UUID, conversationId: String, upTo: Long) =
        change(userId, conversationId) { conversation, _ ->
            val readUpTo = minOf(upTo, lastSentAt(conversation.id))
            if (readUpTo <= conversation.member(userId).readUpTo) return@change Change(isMade = false, Unit)
            updateReadUpTo(conversation.id, userId, readUpTo)
            Change(isMade = true, Unit)
        }

    /** Someone who isn't in the conversation is ignored, not told. */
    suspend fun typing(userId: UUID, conversationId: String) {
        val id = parseUuid(conversationId) ?: return
        val other = store.transaction { findConversation(id, userId) }?.other(userId) ?: return
        if (other.isListed) live.send(other.userId, LiveSignal.Typing(conversationId).encode())
    }

    /** The message has the transfer's id, so hearing of it again adds nothing. */
    override suspend fun onPersonTransfer(transferId: UUID, authorId: UUID, otherId: UUID) {
        // Someone may have deleted their account meanwhile, and the conversation with it.
        if (users.find(listOf(authorId, otherId)).size < 2) return
        val conversationId = store.transaction { conversationBetween(authorId, otherId) }
        change(authorId, conversationId.toString()) { conversation, version ->
            val message = MessageRecord(
                id = transferId,
                conversationId = conversation.id,
                senderId = authorId,
                text = "",
                sentAt = nextSentAt(conversation.id),
                version = version,
                replyToId = null,
                transferId = transferId,
            )
            val isAdded = addMessage(message)
            if (isAdded) conversation.members.forEach { member -> list(conversation.id, member.userId) }
            Change(isAdded, Unit)
        }
    }

    /** Two messages in one millisecond, or a clock set back, must not change the order. */
    private fun ChatRecords.nextSentAt(conversationId: UUID): Long =
        maxOf(clock.millis(), lastSentAt(conversationId) + 1)

    /** Whether anything was changed: if not, the version stays and nobody is told. */
    private class Change<R>(val isMade: Boolean, val result: R)

    private suspend fun <R> change(
        userId: UUID,
        conversationId: String,
        block: ChatRecords.(ConversationRecord, version: Long) -> Change<R>,
    ): R {
        val (change, signal, members) = store.transaction {
            val conversation = requireConversation(lockConversation(uuid(conversationId), userId))
            val version = conversation.version + 1
            val change = block(conversation, version)
            if (change.isMade) updateVersion(conversation.id, version)
            Triple(change, LiveSignal.Changed(conversation.id.toString(), version), conversation.members)
        }
        // After the transaction: whoever hears of the change must find it. Also to the sender's other devices.
        if (change.isMade) members.forEach { live.send(it.userId, signal.encode()) }
        return change.result
    }

    private fun requireConversation(found: ConversationRecord?): ConversationRecord =
        found ?: throw conversationNotFound()

    private fun requireMine(message: MessageRecord, userId: UUID, conversation: ConversationRecord) {
        if (message.senderId != userId || message.conversationId != conversation.id) throw messageTaken()
    }

    private fun validText(text: String): String =
        text.trim().also { requireValid("text", it, ChatRules.MAX_TEXT_LENGTH) }

    private fun requireValid(field: String, value: String, maxLength: Int) {
        val code = when {
            value.isBlank() -> ValidationCodes.REQUIRED
            value.length > maxLength -> ValidationCodes.TOO_LONG
            // PostgreSQL can't store it.
            '\u0000' in value -> ValidationCodes.INVALID_FORMAT
            else -> return
        }
        throw validationFailed(listOf(FieldError(field, code)))
    }

    private fun ConversationRecord.toResponse(userId: UUID, person: User) = ConversationResponse(
        id = id.toString(),
        person = PersonResponse(person.id.toString(), person.name, person.email.takeIf { member(userId).knowsEmail }),
        version = version,
        myReadUpTo = member(userId).readUpTo,
        theirReadUpTo = other(userId).readUpTo,
    )

    private fun MessageRecord.toResponse(reactions: List<ReactionRecord>) = MessageResponse(
        id = id.toString(),
        senderId = senderId.toString(),
        text = text,
        sentAt = sentAt,
        version = version,
        replyToId = replyToId?.toString(),
        isEdited = isEdited,
        isDeleted = isDeleted,
        reactions = reactions.map { ReactionResponse(it.userId.toString(), it.emoji) },
        transferId = transferId?.toString(),
    )

    private companion object {
        const val PAGE_SIZE = 200
    }
}

private fun personNotFound() =
    ApiException(HttpStatusCode.NotFound, ChatApiErrorCodes.PERSON_NOT_FOUND, "Nobody has this email or id")

private fun conversationNotFound() = notFound("This conversation")

private fun messageTaken() =
    ApiException(HttpStatusCode.Conflict, ApiErrorCodes.VERSION_CONFLICT, "Another message has this id")
