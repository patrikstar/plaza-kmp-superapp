package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.feature.chat.contract.ChangesResponse
import io.github.patrikstar.plaza.feature.chat.contract.ConversationResponse
import io.github.patrikstar.plaza.feature.chat.contract.MessageResponse
import io.github.patrikstar.plaza.feature.chat.contract.PersonResponse
import io.github.patrikstar.plaza.feature.chat.database.ChatContactEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatConversationEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatDao
import io.github.patrikstar.plaza.feature.chat.database.ChatMessageEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatParticipantEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatReactionEntity
import io.github.patrikstar.plaza.feature.chat.database.saveContacts
import io.github.patrikstar.plaza.feature.chat.database.saveConversations
import io.github.patrikstar.plaza.feature.chat.database.saveParticipants
import io.github.patrikstar.plaza.feature.chat.domain.MessageStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Makes the database say what the server says (ADR-035). Each conversation remembers the version it has seen, and asks
 * only for what changed after it. What I did here and the server doesn't know yet (the outbox) wins until it is sent.
 *
 * Throws when the server can't be asked. One sync at a time: the others wait.
 */
internal class ChatSync(
    private val dao: ChatDao,
    private val transactions: DatabaseTransactions,
    private val server: ChatServer,
    private val currentUser: CurrentUser,
    private val typing: TypingPeople,
) {
    private val syncing = Mutex()

    suspend fun syncAll(userId: String): Unit = syncing.withLock {
        // Read before asking: one that is added meanwhile isn't in the answer, and must not be taken for a deleted one.
        val known = dao.conversations()
        val current = server.conversations().getOrThrow()
        val currentIds = current.map { it.id }.toSet()
        writeAs(userId) { known.filter { it.id !in currentIds }.forEach { remove(it) } }

        val versions = known.associate { it.id to it.syncedVersion }
        current.filter { it.version != versions[it.id] }.forEach { fetch(userId, it.id) }
    }

    /** @param version what the conversation is known to be at; nothing to do when that much is here already. */
    suspend fun sync(userId: String, conversationId: String, version: Long = Long.MAX_VALUE): Unit =
        syncing.withLock { fetch(userId, conversationId, version) }

    private suspend fun fetch(userId: String, conversationId: String, version: Long = Long.MAX_VALUE) {
        do {
            val after = dao.conversation(conversationId)?.syncedVersion ?: 0
            if (after >= version) return
            val changes = when (val result = server.changes(conversationId, after)) {
                is Outcome.Success -> result.value
                is Outcome.Failure -> {
                    // The other person deleted their account, and the conversation went with it.
                    if (result.error.code != CommonErrorCodes.NOT_FOUND) result.getOrThrow()
                    writeAs(userId) { dao.conversation(conversationId)?.let { remove(it) } }
                    return
                }
            }
            val isWritten = writeAs(userId) { apply(userId, changes) }
        } while (changes.hasMore && isWritten)
    }

    /** A conversation the server has just told about; its messages, if any, come with the next sync. */
    suspend fun add(userId: String, conversation: ConversationResponse) {
        writeAs(userId) { save(conversation, syncedVersion = 0) }
    }

    /**
     * `false` when [userId] isn't signed in any more: their data is erased, or about to be, and nothing may be added after
     * that. Checked inside the transaction: the session ends before the data goes.
     */
    private suspend fun writeAs(userId: String, block: suspend () -> Unit): Boolean = transactions.write {
        val isSignedIn = currentUser.id.first() == userId
        if (isSignedIn) block()
        isSignedIn
    }

    private suspend fun remove(conversation: ChatConversationEntity) {
        dao.deleteConversation(conversation.id)
        conversation.contactId?.let { dao.deleteContact(it) }
    }

    private suspend fun apply(userId: String, changes: ChangesResponse) {
        val conversation = changes.conversation
        val lastVersion = if (changes.hasMore) changes.messages.last().version else conversation.version
        save(conversation, lastVersion)
        changes.messages.forEach { apply(userId, conversation, it) }
        dao.markReceivedAsRead(conversation.id, conversation.myReadUpTo)
        dao.markMineAsRead(conversation.id, conversation.theirReadUpTo)
    }

    private suspend fun save(conversation: ConversationResponse, syncedVersion: Long) {
        val person = conversation.person
        val synced = maxOf(syncedVersion, dao.conversation(conversation.id)?.syncedVersion ?: 0)
        dao.saveContacts(listOf(person.toEntity()))
        dao.saveConversations(listOf(ChatConversationEntity(conversation.id, groupTitle = null, person.id, synced)))
        dao.saveParticipants(listOf(ChatParticipantEntity(conversation.id, person.id, isRemoved = false)))
    }

    private suspend fun apply(userId: String, conversation: ConversationResponse, message: MessageResponse) {
        val stored = dao.message(message.id)
        val queued = dao.queuedKinds(message.id)
        val isMine = message.senderId == userId
        // Deleted here, and the server may not know yet: it stays deleted.
        val isDeleted = message.isDeleted || stored?.isDeleted == true
        val changedHere = stored?.takeIf { OutboxKind.Edit.key in queued || OutboxKind.Message.key in queued }
        val isRead = conversation.myReadUpTo >= message.sentAt
        val updated = ChatMessageEntity(
            id = message.id,
            conversationId = conversation.id,
            senderId = message.senderId.takeUnless { isMine },
            text = if (isDeleted) "" else changedHere?.text ?: message.text,
            sentAt = message.sentAt,
            status = when {
                !isMine -> null
                stored?.status == MessageStatus.Read.key -> MessageStatus.Read.key
                else -> MessageStatus.Sent.key
            },
            isUnread = !isMine && !isDeleted && (stored?.isUnread ?: !isRead),
            replyToId = message.replyToId,
            isEdited = changedHere?.isEdited ?: message.isEdited,
            isDeleted = isDeleted,
            transferId = message.transferId,
        )
        if (stored == null) dao.insertMessages(listOf(updated)) else dao.updateMessage(updated)
        if (stored == null && !isMine) typing.set(conversation.id, message.senderId, isTyping = false)

        val myReaction = if (OutboxKind.Reaction.key in queued) {
            dao.reaction(message.id, ChatReactionEntity.ME)
        } else {
            message.reactions.firstOrNull { it.userId == userId }?.emoji
        }
        dao.deleteReactions(message.id)
        if (isDeleted) return
        myReaction?.let { dao.putReaction(ChatReactionEntity(message.id, ChatReactionEntity.ME, it)) }
        message.reactions.filter { it.userId != userId }
            .forEach { dao.putReaction(ChatReactionEntity(message.id, it.userId, it.emoji)) }
    }

    private fun PersonResponse.toEntity() = ChatContactEntity(id, name, email)
}
