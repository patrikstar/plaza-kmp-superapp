package io.github.patrikstar.plaza.feature.chat.domain

/** Given by the server: two people have one conversation, whoever starts it. */
public data class ConversationId(val value: String)

/**
 * A row of the chat list.
 *
 * @property lastMessage `null` for a group nobody wrote in yet; a direct chat is listed from its first message.
 */
public data class ConversationSummary(
    val id: ConversationId,
    val title: String,
    val isGroup: Boolean,
    val lastMessage: Message?,
    val unreadCount: Int,
)

/**
 * @property participants everyone but me who can still write, by name.
 * @property account where to send money to the other person of a direct chat, as an IBAN or a card number; `null` when
 *   not known, and for a group.
 * @property canUseMoney `false` until Banking is on the server too (ADR-035): a payment here would never reach them.
 */
public data class Conversation(
    val id: ConversationId,
    val title: String,
    val isGroup: Boolean,
    val participants: List<String>,
    val account: String? = null,
    val canUseMoney: Boolean = false,
)
