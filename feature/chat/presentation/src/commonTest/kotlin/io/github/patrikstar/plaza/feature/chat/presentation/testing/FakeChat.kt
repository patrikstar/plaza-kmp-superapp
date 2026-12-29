package io.github.patrikstar.plaza.feature.chat.presentation.testing

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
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
import io.github.patrikstar.plaza.feature.chat.domain.MessagesPage
import io.github.patrikstar.plaza.feature.transfers.api.TransferCards
import io.github.patrikstar.plaza.feature.transfers.api.TransferId
import io.github.patrikstar.plaza.feature.transfers.api.TransferSummary
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

internal val TODAY = LocalDate(2026, 12, 21)
internal val LVIV = Conversation(ConversationId("lviv-chat"), "Weekend in Lviv", true, listOf("Olena", "Taras"))
internal val MARTA = Conversation(
    ConversationId("marta-chat"),
    "Marta",
    isGroup = false,
    participants = listOf("Marta"),
    person = ContactId("marta"),
)
internal val OLENA = MessageAuthor.Other(ContactId("olena"), "Olena")
internal val ME = MessageAuthor.Me(MessageStatus.Read)

internal fun message(id: String, author: MessageAuthor, sentAt: LocalDateTime, text: String = "text $id") =
    Message(MessageId(id), author, text, sentAt)

/** "UAH 35000": real output depends on the platform's locale data. */
internal object FakeMoneyFormatter : MoneyFormatter {
    override fun formatAbsolute(money: Money): String = "${money.currency.code} ${money.amountMinor}"
}

/** [messages] newest first; the cursor's `sentAt` isn't used, its id is enough. */
internal class FakeChatRepository : ChatRepository {
    var refreshOutcome: Outcome<Unit> = Outcome.Success(Unit)
    var refreshes = 0

    override suspend fun refresh(): Outcome<Unit> {
        refreshes++
        return refreshOutcome
    }

    val conversations = MutableStateFlow(emptyList<ConversationSummary>())
    val conversation = MutableStateFlow<Conversation?>(LVIV)
    val contacts = MutableStateFlow(emptyList<Contact>())
    val typing = MutableStateFlow(emptyMap<ConversationId, List<String>>())
    val unread = MutableStateFlow(0)
    val isOnline = MutableStateFlow(true)
    val messages = MutableStateFlow(emptyList<Message>())

    val sent = mutableListOf<String>()
    var repliedTo: String? = null
    val edited = mutableListOf<Pair<String, String>>()
    val deleted = mutableListOf<String>()
    val reacted = mutableListOf<Pair<String, String?>>()
    val retried = mutableListOf<String>()
    val pageSizes = mutableListOf<Int>()
    val added = mutableListOf<String>()
    var typingReports = 0
    var markReadCalls = 0
    var failure: AppError? = null

    /** Thrown by [observeMessageChanges] and by one conversation's [observeUnreadCount], like a database that can't be read. */
    var changesFailure: Exception? = null
    var unreadFailure: Exception? = null

    override fun observeConversations(): Flow<List<ConversationSummary>> = conversations

    override fun observeConversation(id: ConversationId): Flow<Conversation?> = conversation.map { found ->
        found?.takeIf { it.id == id }
    }

    override fun observeContacts(): Flow<List<Contact>> = contacts

    override fun observeTyping(): Flow<Map<ConversationId, List<String>>> = typing

    override fun observeUnreadCount(): Flow<Int> = unread

    override fun observeUnreadCount(id: ConversationId): Flow<Int> =
        unread.onEach { unreadFailure?.let { throw it } }

    override suspend fun openDirectChat(contact: ContactId): Outcome<ConversationId> =
        outcome { ConversationId("${contact.value}-chat") }

    override suspend fun addPerson(email: String): Outcome<ConversationId> = outcome {
        added += email
        ConversationId("$email-chat")
    }

    override fun reportTyping(id: ConversationId) {
        typingReports++
    }

    override fun observeIsOnline(): Flow<Boolean> = isOnline

    override suspend fun messagesPage(id: ConversationId, after: MessageCursor?, limit: Int): Outcome<MessagesPage> {
        pageSizes += limit
        val from = after?.let { cursor -> messages.value.indexOfFirst { it.id == cursor.id } + 1 } ?: 0
        val page = messages.value.drop(from).take(limit)
        val next = page.lastOrNull()?.takeIf { page.size == limit }?.let { MessageCursor(0, it.id) }
        return Outcome.Success(MessagesPage(page, next))
    }

    override fun observeMessageChanges(): Flow<Unit> = messages.map { changesFailure?.let { throw it } }

    override suspend fun sendMessage(id: ConversationId, text: String, replyTo: MessageId?): Outcome<Unit> = outcome {
        sent += text
        repliedTo = replyTo?.value
    }

    override suspend fun editMessage(id: MessageId, text: String): Outcome<Unit> = outcome {
        edited += id.value to text
    }

    override suspend fun deleteMessage(id: MessageId): Outcome<Unit> = outcome { deleted += id.value }

    override suspend fun react(id: MessageId, emoji: String?): Outcome<Unit> = outcome { reacted += id.value to emoji }

    override suspend fun retryMessage(id: MessageId): Outcome<Unit> = outcome { retried += id.value }

    override suspend fun markRead(id: ConversationId): Outcome<Unit> = outcome {
        markReadCalls++
        unread.value = 0
    }

    private inline fun <T> outcome(block: () -> T): Outcome<T> =
        failure?.let { Outcome.Failure(it) } ?: Outcome.Success(block())
}

internal class FakeTransferCards : TransferCards {
    val transfers = MutableStateFlow(emptyMap<TransferId, TransferSummary>())
    val declined = mutableListOf<String>()
    val cancelled = mutableListOf<String>()
    var failure: AppError? = null

    override fun observeAll(): Flow<Map<TransferId, TransferSummary>> = transfers

    override suspend fun decline(id: TransferId): Outcome<Unit> {
        declined += id.value
        return failure?.let { Outcome.Failure(it) } ?: Outcome.Success(Unit)
    }

    override suspend fun cancel(id: TransferId): Outcome<Unit> {
        cancelled += id.value
        return failure?.let { Outcome.Failure(it) } ?: Outcome.Success(Unit)
    }
}
