package io.github.patrikstar.plaza.feature.chat.ui.conversation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.chat.presentation.MessageStatusUi
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.ConversationItem
import io.github.patrikstar.plaza.feature.chat.ui.StatusIcon
import io.github.patrikstar.plaza.feature.chat.ui.clockTime
import io.github.patrikstar.plaza.feature.chat.ui.resources.Res
import io.github.patrikstar.plaza.feature.chat.ui.resources.conversation_retry_action
import io.github.patrikstar.plaza.feature.chat.ui.resources.conversation_retry_hint
import io.github.patrikstar.plaza.feature.chat.ui.resources.you
import io.github.patrikstar.plaza.feature.chat.ui.statusText
import org.jetbrains.compose.resources.stringResource

/**
 * One message: mine at the end in the brand color, theirs at the start. [authorName] above it when the screen has to
 * say who wrote it. A failed one is sent again with a tap.
 */
@Composable
internal fun MessageBubble(message: ConversationItem.Message, authorName: String?, onRetry: () -> Unit) {
    val isFailed = message.myStatus == MessageStatusUi.Failed
    // Sides and colors say nothing to a screen reader: the author, the text, the time and the status in one phrase.
    val description = listOfNotNull(
        if (message.isMine) stringResource(Res.string.you) else message.authorName,
        message.text,
        clockTime(message.hour, message.minute),
        message.myStatus?.let { statusText(it) },
    ).joinToString()
    Column(
        horizontalAlignment = if (message.isMine) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xxs),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isFailed) {
                    val label = stringResource(Res.string.conversation_retry_action)
                    Modifier.clickable(onClickLabel = label, onClick = onRetry)
                } else {
                    Modifier
                },
            )
            .clearAndSetSemantics { contentDescription = description },
    ) {
        if (authorName != null) {
            Text(authorName, style = PlazaTheme.typography.caption, color = PlazaTheme.colors.textSecondary)
        }
        Bubble(message)
        if (isFailed) {
            Text(
                text = stringResource(Res.string.conversation_retry_hint),
                style = PlazaTheme.typography.caption,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun Bubble(message: ConversationItem.Message) {
    val colors = PlazaTheme.colors
    val content = if (message.isMine) colors.onBrand else colors.textPrimary
    val details = if (message.isMine) colors.onBrand else colors.textSecondary
    Surface(
        shape = RoundedCornerShape(PlazaRadius.lg),
        color = if (message.isMine) colors.brandPrimary else colors.surfaceDefault,
        contentColor = content,
        border = if (message.isMine) null else BorderStroke(1.dp, colors.borderSubtle),
        modifier = Modifier.widthIn(max = BubbleMaxWidth),
    ) {
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.padding(horizontal = PlazaSpacing.sm, vertical = PlazaSpacing.xs),
        ) {
            Text(message.text, style = PlazaTheme.typography.body, modifier = Modifier.align(Alignment.Start))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xxs),
            ) {
                Text(
                    text = clockTime(message.hour, message.minute),
                    style = PlazaTheme.typography.caption,
                    color = details,
                )
                message.myStatus?.let { StatusIcon(it, tint = details) }
            }
        }
    }
}

/** Leaves room on the other side, so whose message it is shows at a glance; a comfortable line on a tablet. */
private val BubbleMaxWidth = 300.dp

@Composable
private fun PreviewBubbles() {
    fun mine(text: String, status: MessageStatusUi) = ConversationItem.Message(text, text, status, null, 14, 5)
    Column(verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) {
        MessageBubble(ConversationItem.Message("1", "Hi all!", null, "Olena", 14, 4), authorName = "Olena") {}
        MessageBubble(mine("Hey", MessageStatusUi.Read), null) {}
        MessageBubble(
            mine("Shall we take the train at nine, or is that too early for everyone?", MessageStatusUi.Sent),
            null,
        ) {
        }
        MessageBubble(mine("Tickets are cheaper today", MessageStatusUi.Sending), null) {}
        MessageBubble(mine("Hello?", MessageStatusUi.Failed), null) {}
    }
}

@Preview
@Composable
private fun MessageBubbleDarkPreview() {
    PlazaTheme(darkTheme = true) { PreviewBubbles() }
}

@Preview
@Composable
private fun MessageBubbleLightPreview() {
    PlazaTheme(darkTheme = false) { PreviewBubbles() }
}
