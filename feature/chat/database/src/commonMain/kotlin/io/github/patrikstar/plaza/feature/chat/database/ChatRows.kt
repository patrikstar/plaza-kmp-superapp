package io.github.patrikstar.plaza.feature.chat.database

import androidx.room3.ColumnInfo
import androidx.room3.Embedded

/** A message with its sender's name (`null` for mine), and the message it answers if this device has it. */
public data class MessageRow(
    @Embedded val message: ChatMessageEntity,
    @ColumnInfo(name = "sender_name") val senderName: String?,
    @Embedded(prefix = "q_") val quoted: QuotedRow?,
)

public data class QuotedRow(
    val id: String,
    val text: String,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean,
    @ColumnInfo(name = "sender_name") val senderName: String?,
    @Embedded val money: MoneyColumns?,
)

/** The outbox's next entry with its message. */
public data class OutgoingRow(
    @Embedded(prefix = "o_") val entry: ChatOutboxEntity,
    @Embedded val message: ChatMessageEntity,
)

public data class ConversationRow(
    val id: String,
    val title: String,
    @ColumnInfo(name = "is_group") val isGroup: Boolean,
)

/** A conversation in the list: its [lastMessage] (`null` when empty) and how many are unread. */
public data class ConversationSummaryRow(
    @Embedded(prefix = "c_") val conversation: ConversationRow,
    @Embedded val lastMessage: ChatMessageEntity?,
    @ColumnInfo(name = "sender_name") val senderName: String?,
    @ColumnInfo(name = "unread_count") val unreadCount: Int,
)

public data class ContactRow(
    val id: String,
    val name: String,
    @ColumnInfo(name = "group_name") val groupName: String?,
)
