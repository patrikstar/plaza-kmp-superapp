package io.github.patrikstar.plaza.feature.chat.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

/** Every query of Chat. Flows emit again whenever a table they read changes, with an equal value too. */
@Dao
public interface ChatDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public suspend fun insertNewContacts(contacts: List<ChatContactEntity>)

    @Update
    public suspend fun updateContacts(contacts: List<ChatContactEntity>)

    @Query("SELECT * FROM chat_contact ORDER BY name COLLATE NOCASE, id")
    public fun observeContacts(): Flow<List<ChatContactEntity>>

    @Query("DELETE FROM chat_contact WHERE id = :id")
    public suspend fun deleteContact(id: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public suspend fun insertNewConversations(conversations: List<ChatConversationEntity>)

    @Update
    public suspend fun updateConversations(conversations: List<ChatConversationEntity>)

    @Query("SELECT * FROM chat_conversation")
    public suspend fun conversations(): List<ChatConversationEntity>

    @Query("SELECT * FROM chat_conversation WHERE id = :id")
    public suspend fun conversation(id: String): ChatConversationEntity?

    @Query("SELECT id FROM chat_conversation WHERE contact_id = :contactId")
    public suspend fun directConversationId(contactId: String): String?

    /** With everything in it. */
    @Query("DELETE FROM chat_conversation WHERE id = :id")
    public suspend fun deleteConversation(id: String)

    @Query("SELECT EXISTS(SELECT 1 FROM chat_conversation WHERE id = :id)")
    public suspend fun hasConversation(id: String): Boolean

    @Query(
        """
        SELECT c.id, COALESCE(c.group_title, p.name) AS title, c.contact_id IS NULL AS is_group
        FROM chat_conversation c LEFT JOIN chat_contact p ON p.id = c.contact_id
        WHERE c.id = :id
        """,
    )
    public fun observeConversation(id: String): Flow<ConversationRow?>

    /** Direct chats without a message aren't listed: opening one and leaving it is not a conversation yet. */
    @Query(
        """
        SELECT c.id AS c_id, COALESCE(c.group_title, p.name) AS c_title, c.contact_id IS NULL AS c_is_group,
            m.*, s.name AS sender_name,
            (SELECT COUNT(*) FROM chat_message u WHERE u.conversation_id = c.id AND u.is_unread = 1) AS unread_count
        FROM chat_conversation c
        LEFT JOIN chat_contact p ON p.id = c.contact_id
        LEFT JOIN chat_message m ON m.id =
            (SELECT l.id FROM chat_message l WHERE l.conversation_id = c.id ORDER BY l.sent_at DESC, l.id DESC LIMIT 1)
        LEFT JOIN chat_contact s ON s.id = m.sender_id
        WHERE m.id IS NOT NULL OR c.contact_id IS NULL
        ORDER BY m.sent_at IS NULL, m.sent_at DESC, c_title COLLATE NOCASE, c.id
        """,
    )
    public fun observeConversations(): Flow<List<ConversationSummaryRow>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public suspend fun insertNewParticipants(participants: List<ChatParticipantEntity>)

    @Update
    public suspend fun updateParticipants(participants: List<ChatParticipantEntity>)

    @Query(
        """
        SELECT p.* FROM chat_participant m JOIN chat_contact p ON p.id = m.contact_id
        WHERE m.conversation_id = :conversationId AND m.is_removed = 0
        ORDER BY p.name COLLATE NOCASE, p.id
        """,
    )
    public fun observeParticipants(conversationId: String): Flow<List<ChatContactEntity>>

    @Query("SELECT name FROM chat_contact WHERE id = :id")
    public suspend fun contactName(id: String): String?

    @Query("SELECT contact_id FROM chat_participant WHERE conversation_id = :conversationId AND is_removed = 0")
    public suspend fun participantIds(conversationId: String): List<String>

    @Insert
    public suspend fun insertMessages(messages: List<ChatMessageEntity>)

    @Update
    public suspend fun updateMessage(message: ChatMessageEntity)

    @Query("SELECT * FROM chat_message WHERE id = :id")
    public suspend fun message(id: String): ChatMessageEntity?

    @Query("SELECT MAX(sent_at) FROM chat_message WHERE conversation_id = :conversationId")
    public suspend fun lastSentAt(conversationId: String): Long?

    /** One page, newest first, older than the cursor (keyset paging, as in Banking's history, ADR-029). */
    @Query(
        """
        SELECT m.*, s.name AS sender_name,
            q.id AS q_id, q.text AS q_text, q.is_deleted AS q_is_deleted, qs.name AS q_sender_name,
            q.money_kind AS q_money_kind, q.money_amount_minor AS q_money_amount_minor,
            q.money_currency_code AS q_money_currency_code,
            q.money_currency_fraction_digits AS q_money_currency_fraction_digits,
            q.money_status AS q_money_status
        FROM chat_message m
        LEFT JOIN chat_contact s ON s.id = m.sender_id
        LEFT JOIN chat_message q ON q.id = m.reply_to_id
        LEFT JOIN chat_contact qs ON qs.id = q.sender_id
        WHERE m.conversation_id = :conversationId
          AND (:beforeSentAt IS NULL OR m.sent_at < :beforeSentAt OR (m.sent_at = :beforeSentAt AND m.id < :beforeId))
        ORDER BY m.sent_at DESC, m.id DESC
        LIMIT :limit
        """,
    )
    public suspend fun messagesPage(
        conversationId: String,
        beforeSentAt: Long?,
        beforeId: String?,
        limit: Int,
    ): List<MessageRow>

    @Query("SELECT * FROM chat_reaction WHERE message_id IN (:messageIds)")
    public suspend fun reactions(messageIds: List<String>): List<ChatReactionEntity>

    @Query("SELECT emoji FROM chat_reaction WHERE message_id = :messageId AND reactor_id = :reactorId")
    public suspend fun reaction(messageId: String, reactorId: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public suspend fun putReaction(reaction: ChatReactionEntity)

    @Query("DELETE FROM chat_reaction WHERE message_id = :messageId AND reactor_id = :reactorId")
    public suspend fun deleteReaction(messageId: String, reactorId: String)

    @Query("DELETE FROM chat_reaction WHERE message_id = :messageId")
    public suspend fun deleteReactions(messageId: String)

    /** Its emissions are the signal, not its value: a new status changes no count. */
    @Query("SELECT (SELECT COUNT(*) FROM chat_message) + (SELECT COUNT(*) FROM chat_reaction)")
    public fun observeMessagesTables(): Flow<Int>

    @Query("SELECT COUNT(*) FROM chat_message WHERE is_unread = 1")
    public fun observeUnreadCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM chat_message WHERE conversation_id = :conversationId AND is_unread = 1")
    public fun observeUnreadCount(conversationId: String): Flow<Int>

    @Query("UPDATE chat_message SET is_unread = 0 WHERE conversation_id = :conversationId AND is_unread = 1")
    public suspend fun markReceivedAsRead(conversationId: String): Int

    /** What I have read on another device. */
    @Query(
        """
        UPDATE chat_message SET is_unread = 0
        WHERE conversation_id = :conversationId AND is_unread = 1 AND sent_at <= :upTo
        """,
    )
    public suspend fun markReceivedAsRead(conversationId: String, upTo: Long)

    @Query(
        """
        SELECT id FROM chat_message WHERE conversation_id = :conversationId AND sender_id IS NOT NULL
        ORDER BY sent_at DESC, id DESC LIMIT 1
        """,
    )
    public suspend fun newestReceivedId(conversationId: String): String?

    @Query("UPDATE chat_message SET status = :to WHERE id = :id AND status = :from")
    public suspend fun changeStatus(id: String, from: String, to: String): Int

    @Query("UPDATE chat_message SET sent_at = :sentAt WHERE id = :id")
    public suspend fun updateSentAt(id: String, sentAt: Long)

    /** The server has my message, and this is its time there. The other side may have read it already. */
    @Query(
        """
        UPDATE chat_message SET sent_at = :sentAt, status = CASE status WHEN 'read' THEN 'read' ELSE 'sent' END
        WHERE id = :id
        """,
    )
    public suspend fun markSent(id: String, sentAt: Long)

    /** Only what the server has: another message's time is this device's, not to be compared with [upTo]. */
    @Query(
        """
        UPDATE chat_message SET status = 'read'
        WHERE conversation_id = :conversationId AND status = 'sent' AND sent_at <= :upTo
        """,
    )
    public suspend fun markMineAsRead(conversationId: String, upTo: Long)

    @Query("UPDATE chat_message SET text = :text, is_edited = :isEdited WHERE id = :id")
    public suspend fun updateText(id: String, text: String, isEdited: Boolean)

    /** `0` when it already has that status. */
    @Query(
        """
        UPDATE chat_message SET money_status = :status
        WHERE id = :id AND money_kind IS NOT NULL AND money_status != :status
        """,
    )
    public suspend fun updateMoneyStatus(id: String, status: String): Int

    /** The text goes, the place in the conversation stays. */
    @Query("UPDATE chat_message SET text = '', is_deleted = 1 WHERE id = :id")
    public suspend fun markDeleted(id: String)

    @Query("DELETE FROM chat_message WHERE id = :id")
    public suspend fun deleteMessage(id: String)

    @Insert
    public suspend fun enqueue(entry: ChatOutboxEntity)

    @Query(
        """
        SELECT o.position AS o_position, o.message_id AS o_message_id, o.kind AS o_kind, m.*
        FROM chat_outbox o JOIN chat_message m ON m.id = o.message_id
        ORDER BY o.position LIMIT 1
        """,
    )
    public suspend fun nextOutgoing(): OutgoingRow?

    /** What is still to be told about a message. */
    @Query("SELECT kind FROM chat_outbox WHERE message_id = :messageId")
    public suspend fun queuedKinds(messageId: String): List<String>

    @Query(
        """
        DELETE FROM chat_outbox WHERE kind = :kind
          AND message_id IN (SELECT id FROM chat_message WHERE conversation_id = :conversationId)
        """,
    )
    public suspend fun dequeueKind(conversationId: String, kind: String)

    @Query("SELECT COUNT(*) FROM chat_outbox")
    public fun observeOutboxSize(): Flow<Int>

    @Query("DELETE FROM chat_outbox WHERE position = :position")
    public suspend fun dequeue(position: Long)

    @Query("DELETE FROM chat_outbox WHERE message_id = :messageId")
    public suspend fun dequeueAll(messageId: String)
}

/*
 * Insert or update. Not Room's `@Upsert`: it tells a conflict by the text of Android's SQLException, which host tests
 * don't have; and SQLite's own upsert needs API 30.
 */

public suspend fun ChatDao.saveContacts(contacts: List<ChatContactEntity>) {
    insertNewContacts(contacts)
    updateContacts(contacts)
}

public suspend fun ChatDao.saveConversations(conversations: List<ChatConversationEntity>) {
    insertNewConversations(conversations)
    updateConversations(conversations)
}

public suspend fun ChatDao.saveParticipants(participants: List<ChatParticipantEntity>) {
    insertNewParticipants(participants)
    updateParticipants(participants)
}
