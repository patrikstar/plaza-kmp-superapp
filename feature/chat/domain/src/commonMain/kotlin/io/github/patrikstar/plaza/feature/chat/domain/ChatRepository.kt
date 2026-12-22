package io.github.patrikstar.plaza.feature.chat.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow

/**
 * My chats (ADR-031, ADR-035). Everything shown comes from the device's database, which follows the server; sending only
 * queues a message, so it works offline and survives a restart.
 */
public interface ChatRepository {
    /** The chat list, the latest message first; groups nobody wrote in yet come last, by name. */
    public fun observeConversations(): Flow<List<ConversationSummary>>

    /** `null` when there is no such conversation. */
    public fun observeConversation(id: ConversationId): Flow<Conversation?>

    /** Everyone I can write to, by name. */
    public fun observeContacts(): Flow<List<Contact>>

    /** `false` while the server can't be reached: messages wait. */
    public fun observeIsOnline(): Flow<Boolean>

    /** Names of the people writing right now; a conversation nobody writes in is absent. */
    public fun observeTyping(): Flow<Map<ConversationId, List<String>>>

    /** Unread messages in all conversations. */
    public fun observeUnreadCount(): Flow<Int>

    public fun observeUnreadCount(id: ConversationId): Flow<Int>

    /**
     * Finds the account with this email and adds the person to my contacts; the result is our conversation. Needs the
     * server. Fails with [ChatErrorCodes].
     */
    public suspend fun addPerson(email: String): Outcome<ConversationId>

    /** The conversation with this person. */
    public suspend fun openDirectChat(contact: ContactId): Outcome<ConversationId>

    /** I am writing in this conversation right now. Call as often as the text changes. */
    public fun reportTyping(id: ConversationId)

    /** Up to [limit] messages older than [after], the newest ones when it is `null`. */
    public suspend fun messagesPage(id: ConversationId, after: MessageCursor?, limit: Int): Outcome<MessagesPage>

    /** Emits when loaded pages may be out of date: a new message, or a change to one. */
    public fun observeMessageChanges(): Flow<Unit>

    /** Adds my message as [MessageStatus.Sending] and queues it. [text] must pass [MessageText.normalize]. */
    public suspend fun sendMessage(id: ConversationId, text: String, replyTo: MessageId? = null): Outcome<Unit>

    /** What the message [id] asks me for right now; `null` once that is paid or on its way ([Message.canPay]). */
    public suspend fun amountToPay(id: MessageId): Outcome<Money?>

    /**
     * Asks the other person of a direct chat for [amount]. Sending money has no call here: it is a payment in Banking
     * with a [PaymentReference], and its message appears by itself.
     */
    public suspend fun requestMoney(id: ConversationId, amount: Money): Outcome<Unit>

    /** Changes my message for everyone. Nothing happens if it was deleted meanwhile, or the text is the same. */
    public suspend fun editMessage(id: MessageId, text: String): Outcome<Unit>

    /** Deletes my message for everyone: "message deleted" stays in its place, unless nobody ever got it. */
    public suspend fun deleteMessage(id: MessageId): Outcome<Unit>

    /** Sets my reaction to a message, in place of an earlier one; `null` takes it back. */
    public suspend fun react(id: MessageId, emoji: String?): Outcome<Unit>

    /** Queues a [MessageStatus.Failed] message again, as the newest one; any other message is left alone. */
    public suspend fun retryMessage(id: MessageId): Outcome<Unit>

    /** Marks everything received in the conversation so far as read. */
    public suspend fun markRead(id: ConversationId): Outcome<Unit>
}
