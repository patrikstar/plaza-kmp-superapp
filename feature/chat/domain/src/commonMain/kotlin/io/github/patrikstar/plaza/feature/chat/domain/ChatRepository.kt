package io.github.patrikstar.plaza.feature.chat.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import kotlinx.coroutines.flow.Flow

/**
 * My chats (ADR-031). Everything shown comes from the device's database; sending only queues a message, so it works
 * offline and survives a restart.
 */
public interface ChatRepository {
    /** The chat list, the latest message first; groups nobody wrote in yet come last, by name. */
    public fun observeConversations(): Flow<List<ConversationSummary>>

    /** `null` when there is no such conversation. */
    public fun observeConversation(id: ConversationId): Flow<Conversation?>

    /** Everyone I can write to, by name. */
    public fun observeContacts(): Flow<List<Contact>>

    /** Names of the people writing right now; a conversation nobody writes in is absent. */
    public fun observeTyping(): Flow<Map<ConversationId, List<String>>>

    /** Unread messages in all conversations. */
    public fun observeUnreadCount(): Flow<Int>

    public fun observeUnreadCount(id: ConversationId): Flow<Int>

    /** The conversation with this person, created on first use. */
    public suspend fun openDirectChat(contact: ContactId): Outcome<ConversationId>

    /** Up to [limit] messages older than [after], the newest ones when it is `null`. */
    public suspend fun messagesPage(id: ConversationId, after: MessageCursor?, limit: Int): Outcome<MessagesPage>

    /** Emits when loaded pages may be out of date: a new message, or another status. */
    public fun observeMessageChanges(): Flow<Unit>

    /** Adds my message as [MessageStatus.Sending] and queues it. [text] must pass [MessageText.normalize]. */
    public suspend fun sendMessage(id: ConversationId, text: String): Outcome<Unit>

    /** Queues a [MessageStatus.Failed] message again, as the newest one; any other message is left alone. */
    public suspend fun retryMessage(id: MessageId): Outcome<Unit>

    /** Marks everything received in the conversation so far as read. */
    public suspend fun markRead(id: ConversationId): Outcome<Unit>
}
