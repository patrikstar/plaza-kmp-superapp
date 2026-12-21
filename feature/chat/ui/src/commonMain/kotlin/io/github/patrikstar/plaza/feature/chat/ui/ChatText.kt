package io.github.patrikstar.plaza.feature.chat.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.feature.chat.presentation.ChatDay
import io.github.patrikstar.plaza.feature.chat.presentation.MessageStatusUi
import io.github.patrikstar.plaza.feature.chat.ui.resources.Res
import io.github.patrikstar.plaza.feature.chat.ui.resources.day_long
import io.github.patrikstar.plaza.feature.chat.ui.resources.day_short
import io.github.patrikstar.plaza.feature.chat.ui.resources.day_today
import io.github.patrikstar.plaza.feature.chat.ui.resources.day_yesterday
import io.github.patrikstar.plaza.feature.chat.ui.resources.ic_status_failed
import io.github.patrikstar.plaza.feature.chat.ui.resources.ic_status_read
import io.github.patrikstar.plaza.feature.chat.ui.resources.ic_status_sending
import io.github.patrikstar.plaza.feature.chat.ui.resources.ic_status_sent
import io.github.patrikstar.plaza.feature.chat.ui.resources.status_failed
import io.github.patrikstar.plaza.feature.chat.ui.resources.status_read
import io.github.patrikstar.plaza.feature.chat.ui.resources.status_sending
import io.github.patrikstar.plaza.feature.chat.ui.resources.status_sent
import io.github.patrikstar.plaza.feature.chat.ui.resources.typing_direct
import io.github.patrikstar.plaza.feature.chat.ui.resources.typing_many
import io.github.patrikstar.plaza.feature.chat.ui.resources.typing_one
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** "Today", "Yesterday", or "December 18, 2026" in the user's language. */
@Composable
internal fun dayText(day: ChatDay): String = when {
    day.isToday -> stringResource(Res.string.day_today)
    day.isYesterday -> stringResource(Res.string.day_yesterday)
    else -> stringResource(Res.string.day_long, day.day, PlazaStrings.monthInDate(day.month), day.year)
}

/** When a chat was last written in, as short as it can be: "14:05", "Yesterday", "December 18". */
@Composable
internal fun lastMessageTime(day: ChatDay, hour: Int, minute: Int): String = when {
    day.isToday -> clockTime(hour, minute)
    day.isYesterday -> stringResource(Res.string.day_yesterday)
    else -> stringResource(Res.string.day_short, day.day, PlazaStrings.monthInDate(day.month))
}

/** 24-hour `14:05`: the format both of the app's languages use. */
internal fun clockTime(hour: Int, minute: Int): String =
    "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

/** "typing…", in a group with the names; `null` when nobody is. */
@Composable
internal fun typingText(names: List<String>, isGroup: Boolean): String? = when {
    names.isEmpty() -> null
    !isGroup -> stringResource(Res.string.typing_direct)
    names.size == 1 -> stringResource(Res.string.typing_one, names.single())
    else -> stringResource(Res.string.typing_many, names.joinToString())
}

@Composable
internal fun statusText(status: MessageStatusUi): String = stringResource(
    when (status) {
        MessageStatusUi.Sending -> Res.string.status_sending
        MessageStatusUi.Sent -> Res.string.status_sent
        MessageStatusUi.Read -> Res.string.status_read
        MessageStatusUi.Failed -> Res.string.status_failed
    },
)

/** A clock, one tick, two ticks, an exclamation mark: four shapes, so the color says nothing alone (ADR-010). */
@Composable
internal fun StatusIcon(status: MessageStatusUi, tint: Color, modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(
            when (status) {
                MessageStatusUi.Sending -> Res.drawable.ic_status_sending
                MessageStatusUi.Sent -> Res.drawable.ic_status_sent
                MessageStatusUi.Read -> Res.drawable.ic_status_read
                MessageStatusUi.Failed -> Res.drawable.ic_status_failed
            },
        ),
        contentDescription = statusText(status),
        tint = tint,
        modifier = modifier.size(16.dp),
    )
}
