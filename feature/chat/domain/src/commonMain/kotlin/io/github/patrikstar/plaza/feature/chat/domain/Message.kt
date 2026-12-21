package io.github.patrikstar.plaza.feature.chat.domain

import kotlinx.datetime.LocalDateTime

public data class MessageId(val value: String)

/** @property sentAt in the device's time zone. */
public data class Message(
    val id: MessageId,
    val author: MessageAuthor,
    val text: String,
    val sentAt: LocalDateTime,
)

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
