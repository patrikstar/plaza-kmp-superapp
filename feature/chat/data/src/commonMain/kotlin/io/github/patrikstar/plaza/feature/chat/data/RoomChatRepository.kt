package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.core.common.error.CodedError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.feature.chat.database.ChatConversationEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatDao
import io.github.patrikstar.plaza.feature.chat.database.ChatDemoSeedEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatMessageEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatOutboxEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatParticipantEntity
import io.github.patrikstar.plaza.feature.chat.database.saveContacts
import io.github.patrikstar.plaza.feature.chat.database.saveConversations
import io.github.patrikstar.plaza.feature.chat.database.saveParticipants
import io.github.patrikstar.plaza.feature.chat.domain.ChatRepository
import io.github.patrikstar.plaza.feature.chat.domain.Contact
import io.github.patrikstar.plaza.feature.chat.domain.ContactId
import io.github.patrikstar.plaza.feature.chat.domain.Conversation
import io.github.patrikstar.plaza.feature.chat.domain.ConversationId
import io.github.patrikstar.plaza.feature.chat.domain.ConversationSummary
import io.github.patrikstar.plaza.feature.chat.domain.Message
import io.github.patrikstar.plaza.feature.chat.domain.MessageAuthor
import io.github.patrikstar.plaza.feature.chat.domain.MessageCursor
import io.github.patrikstar.plaza.feature.chat.domain.MessageId
import io.github.patrikstar.plaza.feature.chat.domain.MessageStatus
import io.github.patrikstar.plaza.feature.chat.domain.MessageText
import io.github.patrikstar.plaza.feature.chat.domain.MessagesPage
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * Chats in the app database (ADR-031). The only thing it does with the other side is queue messages for
 * [OutboxSender]; what comes back is written by [EventReceiver] and shows up through the same Flows.
 *
 * The demo chats are added once per install, on first use.
 */
internal class RoomChatRepository(
    private val dao: ChatDao,
    private val transactions: DatabaseTransactions,
    private val typing: TypingPeople,
    private val groupChats: SplitGroupChats,
    private val clock: Clock,
    private val timeZone: () -> TimeZone,
    private val newId: () -> String,
) : ChatRepository {

    /** Only saves a write per call once the demo chats are known to be there; a race just repeats a no-op insert. */
    private val demoChatsAdded = MutableStateFlow(false)

    override fun observeConversations(): Flow<List<ConversationSummary>> =
        dao.observeConversations()
            .onStart { addDemoChatsOnce() }
            .map { rows ->
                rows.map { row ->
                    ConversationSummary(
                        id = ConversationId(row.conversation.id),
                        title = row.conversation.title,
                        isGroup = row.conversation.isGroup,
                        lastMessage = row.lastMessage?.toDomain(row.senderName),
                        unreadCount = row.unreadCount,
                    )
                }
            }
            .distinctUntilChanged()

    /** Catches up with Split first: a group made a moment ago must not look like a missing chat. */
    override fun observeConversation(id: ConversationId): Flow<Conversation?> =
        combine(dao.observeConversation(id.value), dao.observeParticipants(id.value)) { row, participants ->
            row?.let {
                Conversation(
                    id = id,
                    title = it.title,
                    isGroup = it.isGroup,
                    participants = participants.map { person -> person.name },
                )
            }
        }
            .onStart {
                addDemoChatsOnce()
                if (!dao.hasConversation(id.value)) groupChats.update()
            }
            .distinctUntilChanged()

    override fun observeContacts(): Flow<List<Contact>> =
        dao.observeContacts()
            .onStart { addDemoChatsOnce() }
            .map { rows -> rows.map { Contact(ContactId(it.id), it.name, it.groupName) } }
            .distinctUntilChanged()

    override fun observeTyping(): Flow<Map<ConversationId, List<String>>> =
        combine(typing.byConversation, dao.observeContacts()) { byConversation, contacts ->
            val names = contacts.associate { it.id to it.name }
            byConversation.entries.associate { (conversationId, contactIds) ->
                ConversationId(conversationId) to contactIds.mapNotNull(names::get).sorted()
            }
        }.distinctUntilChanged()

    override fun observeUnreadCount(): Flow<Int> =
        dao.observeUnreadCount().onStart { addDemoChatsOnce() }.distinctUntilChanged()

    override fun observeUnreadCount(id: ConversationId): Flow<Int> =
        dao.observeUnreadCount(id.value).distinctUntilChanged()

    override suspend fun openDirectChat(contact: ContactId): Outcome<ConversationId> = outcomeOf {
        val id = ConversationId.direct(contact)
        transactions.write {
            if (!dao.hasContact(contact.value)) throw NotFound("contact ${contact.value}")
            addDirectChat(id, contact)
        }
        id
    }

    override suspend fun messagesPage(id: ConversationId, after: MessageCursor?, limit: Int): Outcome<MessagesPage> =
        outcomeOf {
            val rows = dao.messagesPage(id.value, after?.sentAt, after?.id?.value, limit)
            MessagesPage(
                messages = rows.map { it.message.toDomain(it.senderName) },
                next = rows.lastOrNull()?.message?.takeIf { rows.size == limit }
                    ?.let { MessageCursor(it.sentAt, MessageId(it.id)) },
            )
        }

    override fun observeMessageChanges(): Flow<Unit> = dao.observeMessagesTable().map { }

    override suspend fun sendMessage(id: ConversationId, text: String): Outcome<Unit> = outcomeOf {
        val normalized = requireNotNull(MessageText.normalize(text)) { "The screen doesn't send an invalid text" }
        transactions.write {
            if (!dao.hasConversation(id.value)) throw NotFound("conversation ${id.value}")
            val message = ChatMessageEntity(
                id = newId(),
                conversationId = id.value,
                senderId = null,
                text = normalized,
                sentAt = dao.nextSentAt(id.value, clock),
                status = MessageStatus.Sending.key,
                isUnread = false,
            )
            dao.insertMessages(listOf(message))
            enqueue(message.id)
        }
    }

    override suspend fun retryMessage(id: MessageId): Outcome<Unit> = outcomeOf {
        transactions.write {
            val message = dao.message(id.value) ?: throw NotFound("message ${id.value}")
            val changed = dao.changeStatus(id.value, MessageStatus.Failed.key, MessageStatus.Sending.key)
            // A double tap: already on its way again.
            if (changed == 0) return@write
            // The others get it after everything written meanwhile, so it moves to the end here too.
            dao.updateSentAt(id.value, dao.nextSentAt(message.conversationId, clock))
            enqueue(id.value)
        }
    }

    override suspend fun markRead(id: ConversationId): Outcome<Unit> = outcomeOf { dao.markReceivedAsRead(id.value) }

    private suspend fun enqueue(messageId: String) {
        dao.enqueue(ChatOutboxEntity(messageId = messageId, queuedAt = clock.now().toEpochMilliseconds()))
    }

    private suspend fun addDirectChat(id: ConversationId, contact: ContactId) {
        dao.saveConversations(listOf(ChatConversationEntity(id.value, groupTitle = null, contact.value)))
        dao.saveParticipants(listOf(ChatParticipantEntity(id.value, contact.value, isRemoved = false)))
    }

    private suspend fun addDemoChatsOnce() {
        if (demoChatsAdded.value) return
        transactions.write {
            if (dao.insertDemoSeed(ChatDemoSeedEntity()) == ALREADY_ADDED) return@write
            dao.saveContacts(DemoChats.contacts)
            DemoChats.contacts.map { ContactId(it.id) }.forEach { addDirectChat(ConversationId.direct(it), it) }
            dao.insertMessages(DemoChats.messages(clock.now()))
        }
        demoChatsAdded.value = true
    }

    /** An unknown status (written by a newer version) fails the read loudly. */
    private fun ChatMessageEntity.toDomain(senderName: String?): Message {
        val sender = senderId
        return Message(
            id = MessageId(id),
            author = if (sender == null) {
                MessageAuthor.Me(checkNotNull(status?.let(MessageStatus::byKey)) { "Message $id: status '$status'" })
            } else {
                MessageAuthor.Other(ContactId(sender), senderName.orEmpty())
            },
            text = text,
            sentAt = Instant.fromEpochMilliseconds(sentAt).toLocalDateTime(timeZone()),
        )
    }

    private class NotFound(what: String) : Exception("No $what"), CodedError {
        override val code: String = CommonErrorCodes.NOT_FOUND
    }

    private companion object {
        const val ALREADY_ADDED = -1L
    }
}
