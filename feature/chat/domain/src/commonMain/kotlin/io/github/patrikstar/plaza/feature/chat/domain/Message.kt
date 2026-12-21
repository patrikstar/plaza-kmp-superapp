package io.github.patrikstar.plaza.feature.chat.domain

import kotlinx.datetime.LocalDateTime

public data class MessageId(val value: String)

/**
 * @property text empty once deleted, and with [money].
 * @property sentAt in the device's time zone.
 * @property quote the message this one answers.
 */
public data class Message(
    val id: MessageId,
    val author: MessageAuthor,
    val text: String,
    val sentAt: LocalDateTime,
    val isEdited: Boolean = false,
    val isDeleted: Boolean = false,
    val quote: Quote? = null,
    val reactions: List<Reaction> = emptyList(),
    val money: MoneyCard? = null,
) {
    private val myStatus: MessageStatus? get() = (author as? MessageAuthor.Me)?.status

    /** The other side has it: only then does an answer or a reaction to it mean anything there. */
    private val isDelivered: Boolean
        get() = myStatus.let { it == null || it == MessageStatus.Sent || it == MessageStatus.Read }

    val canReply: Boolean get() = isDelivered && !isDeleted
    val canReact: Boolean get() = isDelivered && !isDeleted

    /** Mine only, however far it got. Never money: that has moved, or somebody was asked for it. */
    val canChange: Boolean get() = author is MessageAuthor.Me && !isDeleted && money == null

    /** Someone asks me for money, and it isn't paid or on its way. */
    val canPay: Boolean
        get() = author is MessageAuthor.Other && money?.kind == MoneyCardKind.Request &&
            (money.status == MoneyCardStatus.Open || money.status == MoneyCardStatus.Rejected)
}

/** A quoted message as it is now, not as it was when quoted. [authorName] `null`: me. */
public data class Quote(
    val messageId: MessageId,
    val authorName: String?,
    val text: String,
    val isDeleted: Boolean,
    val money: MoneyCard? = null,
)

/** Everyone who reacted with [emoji]; a person has at most one reaction to a message. */
public data class Reaction(val emoji: String, val count: Int, val isMine: Boolean) {
    public companion object {
        /** The ones offered; another client may send others. */
        public val Choices: List<String> = listOf("👍", "❤️", "😂", "😮", "😢", "🙏")
    }
}

public sealed interface MessageAuthor {
    /** Only my messages have a [status]: how far each got. */
    public data class Me(val status: MessageStatus) : MessageAuthor

    public data class Other(val id: ContactId, val name: String) : MessageAuthor
}

/** [key] is stored: never renamed once released. */
public enum class MessageStatus(public val key: String) {
    /** In the outbox: not accepted by the other side yet. */
    Sending("sending"),
    Sent("sent"),

    /** In a group: read by everyone in it. */
    Read("read"),

    /** Given up on; stays in the chat until sent again. */
    Failed("failed"),
    ;

    public companion object {
        public fun byKey(key: String): MessageStatus? = entries.firstOrNull { it.key == key }
    }
}

/** Where a page of messages ended: the next one starts with the message just older than this. */
public data class MessageCursor(val sentAt: Long, val id: MessageId)

/** [messages] newest first; [next] is `null` on the last page. */
public data class MessagesPage(val messages: List<Message>, val next: MessageCursor?)

/** Rules for a message's text. */
public object MessageText {
    public const val MAX_LENGTH: Int = 2_000

    /** Trimmed; `null` when blank or longer than [MAX_LENGTH]. */
    public fun normalize(input: String): String? = input.trim().takeIf { it.isNotEmpty() && it.length <= MAX_LENGTH }
}
