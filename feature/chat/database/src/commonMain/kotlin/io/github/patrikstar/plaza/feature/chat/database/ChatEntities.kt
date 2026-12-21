package io.github.patrikstar.plaza.feature.chat.database

import androidx.room3.ColumnInfo
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/** A person (ADR-031). [splitMemberId]: the Split member they came from; `null` for a demo contact. */
@Entity(tableName = "chat_contact", indices = [Index(value = ["split_member_id"], unique = true)])
public data class ChatContactEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "split_member_id") val splitMemberId: String?,
    /** An IBAN or a card number to send money to, if known. */
    val account: String? = null,
)

/** A group chat has a [groupTitle]; a direct one has a [contactId] and is called by that person's name. */
@Entity(
    tableName = "chat_conversation",
    foreignKeys = [
        ForeignKey(entity = ChatContactEntity::class, parentColumns = ["id"], childColumns = ["contact_id"]),
    ],
    indices = [Index(value = ["contact_id"])],
)
public data class ChatConversationEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "group_title") val groupTitle: String?,
    @ColumnInfo(name = "contact_id") val contactId: String?,
)

/** Someone in a conversation besides me. [isRemoved]: left the group; their messages stay, they write no more. */
@Entity(
    tableName = "chat_participant",
    primaryKeys = ["conversation_id", "contact_id"],
    foreignKeys = [
        ForeignKey(
            entity = ChatConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversation_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(entity = ChatContactEntity::class, parentColumns = ["id"], childColumns = ["contact_id"]),
    ],
    indices = [Index(value = ["contact_id"])],
)
public data class ChatParticipantEntity(
    @ColumnInfo(name = "conversation_id") val conversationId: String,
    @ColumnInfo(name = "contact_id") val contactId: String,
    @ColumnInfo(name = "is_removed") val isRemoved: Boolean,
)

/**
 * A message. Mine has no [senderId] and has a [status] (a key of the domain's `MessageStatus`); a received one is the
 * other way round and starts unread. A deleted one keeps its place without its text. [replyToId]: the message it answers;
 * no foreign key, the other side may quote one this device doesn't have. [sentAt] (epoch milliseconds) grows within a conversation, so it orders the chat.
 */
@Entity(
    tableName = "chat_message",
    foreignKeys = [
        ForeignKey(
            entity = ChatConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversation_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(entity = ChatContactEntity::class, parentColumns = ["id"], childColumns = ["sender_id"]),
    ],
    indices = [Index(value = ["conversation_id", "sent_at", "id"]), Index(value = ["sender_id"])],
)
public data class ChatMessageEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "conversation_id") val conversationId: String,
    @ColumnInfo(name = "sender_id") val senderId: String?,
    val text: String,
    @ColumnInfo(name = "sent_at") val sentAt: Long,
    val status: String?,
    @ColumnInfo(name = "is_unread") val isUnread: Boolean,
    @ColumnInfo(name = "reply_to_id") val replyToId: String? = null,
    @ColumnInfo(name = "is_edited") val isEdited: Boolean = false,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @Embedded val money: MoneyColumns? = null,
)

/** Money in a message: what [kind] of card (`transfer`, `request`) and how far the payment got ([status]). */
public data class MoneyColumns(
    @ColumnInfo(name = "money_kind") val kind: String,
    @ColumnInfo(name = "money_amount_minor") val amountMinor: Long,
    @ColumnInfo(name = "money_currency_code") val currencyCode: String,
    @ColumnInfo(name = "money_currency_fraction_digits") val currencyFractionDigits: Int,
    @ColumnInfo(name = "money_status") val status: String,
)

/** Someone's one reaction to a message. [reactorId]: a contact, or [ME]. */
@Entity(
    tableName = "chat_reaction",
    primaryKeys = ["message_id", "reactor_id"],
    foreignKeys = [
        ForeignKey(
            entity = ChatMessageEntity::class,
            parentColumns = ["id"],
            childColumns = ["message_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
public data class ChatReactionEntity(
    @ColumnInfo(name = "message_id") val messageId: String,
    @ColumnInfo(name = "reactor_id") val reactorId: String,
    val emoji: String,
) {
    public companion object {
        public const val ME: String = "me"
    }
}

/**
 * Something about my message or reaction the other side has to be told, in [position] order; the row goes once it is
 * accepted or given up on. [kind] says what; the content is read from the message when it is sent, so the other side
 * always gets the latest.
 */
@Entity(
    tableName = "chat_outbox",
    foreignKeys = [
        ForeignKey(
            entity = ChatMessageEntity::class,
            parentColumns = ["id"],
            childColumns = ["message_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["message_id"])],
)
public data class ChatOutboxEntity(
    @PrimaryKey(autoGenerate = true) val position: Long = 0,
    @ColumnInfo(name = "message_id") val messageId: String,
    val kind: String,
    @ColumnInfo(name = "queued_at") val queuedAt: Long,
)

/** One row once the demo chats were added: they are added once per install. */
@Entity(tableName = "chat_demo_seed")
public data class ChatDemoSeedEntity(
    @PrimaryKey val id: Int = SINGLE_ROW_ID,
) {
    public companion object {
        public const val SINGLE_ROW_ID: Int = 1
    }
}
