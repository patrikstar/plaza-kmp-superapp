package io.github.patrikstar.plaza.feature.chat.presentation

import io.github.patrikstar.plaza.feature.chat.domain.MessageStatus
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.number

/** How far my message got. */
public enum class MessageStatusUi {
    Sending,
    Sent,
    Read,

    /** Not delivered; can be sent again. */
    Failed,
}

/** A day as the UI words it: "Today", "Yesterday", or the date. [month] is `1..12`. */
public data class ChatDay(
    val year: Int,
    val month: Int,
    val day: Int,
    val isToday: Boolean,
    val isYesterday: Boolean,
)

internal fun LocalDate.toChatDay(today: LocalDate) = ChatDay(
    year = year,
    month = month.number,
    day = day,
    isToday = this == today,
    isYesterday = this == today.minus(1, DateTimeUnit.DAY),
)

internal fun MessageStatus.toUi(): MessageStatusUi = when (this) {
    MessageStatus.Sending -> MessageStatusUi.Sending
    MessageStatus.Sent -> MessageStatusUi.Sent
    MessageStatus.Read -> MessageStatusUi.Read
    MessageStatus.Failed -> MessageStatusUi.Failed
}
