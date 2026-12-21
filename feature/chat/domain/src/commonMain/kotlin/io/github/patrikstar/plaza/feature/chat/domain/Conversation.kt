package io.github.patrikstar.plaza.feature.chat.domain

/**
 * Made from what the conversation is with, not at random: opening the same person or the same Split group twice is
 * always the same conversation, whoever creates it first.
 */
public data class ConversationId(val value: String) {
    public companion object {
        public fun direct(contact: ContactId): ConversationId = ConversationId("direct:${contact.value}")

        public fun splitGroup(groupId: String): ConversationId = ConversationId("group:$groupId")
    }
}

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
 * @property participants everyone but me who can still write, by name. A group's are the members of its Split group.
 * @property account where to send money to the other person of a direct chat, as an IBAN or a card number; `null` when
 *   not known, and for a group.
 */
public data class Conversation(
    val id: ConversationId,
    val title: String,
    val isGroup: Boolean,
    val participants: List<String>,
    val account: String? = null,
)
