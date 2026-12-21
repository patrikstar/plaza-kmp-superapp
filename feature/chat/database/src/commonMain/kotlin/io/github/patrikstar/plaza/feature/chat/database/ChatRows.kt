package io.github.patrikstar.plaza.feature.chat.database

import androidx.room3.ColumnInfo
import androidx.room3.Embedded

/** A message with its sender's name (`null` for mine). */
public data class MessageRow(
    @Embedded val message: ChatMessageEntity,
    @ColumnInfo(name = "sender_name") val senderName: String?,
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
