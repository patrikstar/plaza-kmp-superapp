package io.github.patrikstar.plaza.feature.chat.ui.conversation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.format.clockTime
import io.github.patrikstar.plaza.feature.chat.presentation.MessageStatusUi
import io.github.patrikstar.plaza.feature.chat.presentation.MoneyKindUi
import io.github.patrikstar.plaza.feature.chat.presentation.MoneyStatusUi
import io.github.patrikstar.plaza.feature.chat.presentation.MoneyUi
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.ConversationIntent
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.ConversationItem
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.QuoteUi
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.ReactionUi
import io.github.patrikstar.plaza.feature.chat.ui.StatusIcon
import io.github.patrikstar.plaza.feature.chat.ui.moneyKindText
import io.github.patrikstar.plaza.feature.chat.ui.moneyStatusText
import io.github.patrikstar.plaza.feature.chat.ui.moneySummary
import io.github.patrikstar.plaza.feature.chat.ui.resources.Res
import io.github.patrikstar.plaza.feature.chat.ui.resources.conversation_retry_action
import io.github.patrikstar.plaza.feature.chat.ui.resources.conversation_retry_hint
import io.github.patrikstar.plaza.feature.chat.ui.resources.message_answers
import io.github.patrikstar.plaza.feature.chat.ui.resources.message_deleted
import io.github.patrikstar.plaza.feature.chat.ui.resources.message_edited
import io.github.patrikstar.plaza.feature.chat.ui.resources.message_menu
import io.github.patrikstar.plaza.feature.chat.ui.resources.message_reactions
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_cancel
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_decline
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_pay
import io.github.patrikstar.plaza.feature.chat.ui.resources.you
import io.github.patrikstar.plaza.feature.chat.ui.statusText
import org.jetbrains.compose.resources.stringResource

/**
 * One message: mine at the end in the brand color, theirs at the start. [authorName] above it when the screen has to
 * say who wrote it. A failed one is sent again with a tap; a long press opens the menu.
 */
@Composable
internal fun MessageBubble(
    message: ConversationItem.Message,
    authorName: String?,
    onRetry: () -> Unit,
    onMenu: () -> Unit,
    onMoneyIntent: (ConversationIntent) -> Unit,
    onReaction: (String) -> Unit,
) {
    val isFailed = message.myStatus == MessageStatusUi.Failed
    val description = descriptionOf(message)
    val retryLabel = stringResource(Res.string.conversation_retry_action)
    val moneyActions = moneyActions(message.money)
    val menuLabel = stringResource(Res.string.message_menu)
    val haptics = LocalHapticFeedback.current
    val currentOnRetry by rememberUpdatedState(onRetry)
    val currentOnMenu by rememberUpdatedState(onMenu)
    Column(
        horizontalAlignment = if (message.isMine) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xxs),
        modifier = Modifier
            .fillMaxWidth()
            // Not `combinedClickable`: it would announce a tap on every message, and only a failed one has an action.
            .pointerInput(isFailed, message.hasMenu) {
                detectTapGestures(
                    onTap = if (isFailed) ({ currentOnRetry() }) else null,
                    onLongPress = if (message.hasMenu) {
                        {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentOnMenu()
                        }
                    } else {
                        null
                    },
                )
            }
            .clearAndSetSemantics {
                contentDescription = description
                if (isFailed) {
                    onClick(retryLabel) {
                        onRetry()
                        true
                    }
                }
                customActions = moneyActions.map { action ->
                    CustomAccessibilityAction(action.label) {
                        onMoneyIntent(action.intent)
                        true
                    }
                }
                if (message.hasMenu) {
                    onLongClick(menuLabel) {
                        onMenu()
                        true
                    }
                }
            },
    ) {
        if (authorName != null) {
            Text(authorName, style = PlazaTheme.typography.caption, color = PlazaTheme.colors.textSecondary)
        }
        Bubble(message, moneyActions, onMoneyIntent)
        if (message.reactions.isNotEmpty()) Reactions(message.reactions, onReaction)
        if (isFailed) {
            Text(
                text = stringResource(Res.string.conversation_retry_hint),
                style = PlazaTheme.typography.caption,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** Sides and colors say nothing to a screen reader: who, what, when and how far it got, in one phrase. */
@Composable
private fun descriptionOf(message: ConversationItem.Message): String {
    val deleted = stringResource(Res.string.message_deleted)
    val you = stringResource(Res.string.you)
    return listOfNotNull(
        if (message.isMine) you else message.authorName,
        message.quote?.takeUnless { message.isDeleted }?.let { quote ->
            val text = if (quote.isDeleted) deleted else quote.money?.let { moneySummary(it) } ?: quote.text
            stringResource(Res.string.message_answers, quote.authorName ?: you, text)
        },
        if (message.isDeleted) deleted else message.money?.let { moneySummary(it) } ?: message.text,
        (message.money as? MoneyUi.Known)?.let { moneyStatusText(it) },
        if (message.isEdited && !message.isDeleted) stringResource(Res.string.message_edited) else null,
        clockTime(message.hour, message.minute),
        message.myStatus?.let { statusText(it) },
        message.reactions.takeIf { it.isNotEmpty() }?.let { reactions ->
            stringResource(Res.string.message_reactions, reactions.joinToString(" ") { "${it.emoji} ${it.count}" })
        },
    ).joinToString()
}

@Composable
private fun Reactions(reactions: List<ReactionUi>, onReaction: (String) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xxs),
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xxs),
    ) {
        reactions.forEach { reaction ->
            val shape = RoundedCornerShape(PlazaRadius.lg)
            // Not a clickable Surface: that one takes 48 dp of layout, which looks like a hole between messages.
            Surface(
                modifier = Modifier.clip(shape).clickable { onReaction(reaction.emoji) },
                shape = shape,
                color = PlazaTheme.colors.surfaceDefault,
                contentColor = PlazaTheme.colors.textPrimary,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (reaction.isMine) PlazaTheme.colors.brandPrimary else PlazaTheme.colors.borderSubtle,
                ),
            ) {
                Text(
                    text = if (reaction.count > 1) "${reaction.emoji} ${reaction.count}" else reaction.emoji,
                    style = PlazaTheme.typography.caption,
                    modifier = Modifier.padding(horizontal = PlazaSpacing.xs, vertical = PlazaSpacing.xxs),
                )
            }
        }
    }
}

@Composable
private fun QuoteBlock(quote: QuoteUi, color: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        modifier = Modifier.height(IntrinsicSize.Min).padding(bottom = PlazaSpacing.xxs),
    ) {
        Box(Modifier.width(2.dp).fillMaxHeight().background(color))
        Column {
            Text(
                text = quote.authorName ?: stringResource(Res.string.you),
                style = PlazaTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold),
                color = color,
            )
            Text(
                text = when {
                    quote.isDeleted -> stringResource(Res.string.message_deleted)
                    else -> quote.money?.let { moneySummary(it) } ?: quote.text
                },
                style = PlazaTheme.typography.caption,
                fontStyle = if (quote.isDeleted) FontStyle.Italic else null,
                color = color,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Bubble(
    message: ConversationItem.Message,
    moneyActions: List<MoneyAction>,
    onMoneyIntent: (ConversationIntent) -> Unit,
) {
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
            message.quote?.takeUnless { message.isDeleted }?.let { quote ->
                Box(Modifier.align(Alignment.Start)) { QuoteBlock(quote, details) }
            }
            val money = message.money
            if (money != null) {
                Money(money, details, moneyActions, onMoneyIntent, Modifier.align(Alignment.Start))
            } else {
                Text(
                    text = if (message.isDeleted) stringResource(Res.string.message_deleted) else message.text,
                    style = PlazaTheme.typography.body,
                    fontStyle = if (message.isDeleted) FontStyle.Italic else null,
                    modifier = Modifier.align(Alignment.Start),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xxs),
            ) {
                if (message.isEdited && !message.isDeleted) {
                    Text(
                        text = stringResource(Res.string.message_edited),
                        style = PlazaTheme.typography.caption,
                        color = details,
                    )
                }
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

/** A button on a message about money; [isMain] for the one that moves the money. */
private class MoneyAction(val label: String, val intent: ConversationIntent, val isMain: Boolean = false)

@Composable
private fun moneyActions(money: MoneyUi?): List<MoneyAction> {
    if (money !is MoneyUi.Known) return emptyList()
    val pay = stringResource(Res.string.money_pay)
    val decline = stringResource(Res.string.money_decline)
    val cancel = stringResource(Res.string.money_cancel)
    return buildList {
        if (money.canAnswer) {
            add(MoneyAction(pay, ConversationIntent.PayClicked(money.transferId), isMain = true))
            add(MoneyAction(decline, ConversationIntent.DeclineClicked(money.transferId)))
        }
        if (money.canCancel) add(MoneyAction(cancel, ConversationIntent.CancelRequestClicked(money.transferId)))
    }
}

/** What it is, how much, how far it got, and what I can do about it. */
@Composable
private fun Money(
    money: MoneyUi,
    details: Color,
    actions: List<MoneyAction>,
    onIntent: (ConversationIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (money !is MoneyUi.Known) {
        Text(moneySummary(money), modifier, style = PlazaTheme.typography.body, color = details)
        return
    }
    Column(modifier) {
        Text(moneyKindText(money.kind), style = PlazaTheme.typography.caption, color = details)
        Text(money.amount, style = PlazaTheme.typography.title)
        Text(moneyStatusText(money), style = PlazaTheme.typography.caption, color = details)
        if (actions.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.padding(top = PlazaSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
            ) {
                actions.forEach { action ->
                    PlazaButton(
                        text = action.label,
                        onClick = { onIntent(action.intent) },
                        style = if (action.isMain) PlazaButtonStyle.Primary else PlazaButtonStyle.Secondary,
                    )
                }
            }
        }
    }
}

/** Leaves room on the other side, so whose message it is shows at a glance; a comfortable line on a tablet. */
private val BubbleMaxWidth = 300.dp

private val previewRequest = MoneyUi.Known("1", MoneyKindUi.Request, "₴ 350,00", MoneyStatusUi.Open)

@Composable
private fun PreviewBubbles() {
    fun mine(text: String, status: MessageStatusUi) = ConversationItem.Message(text, text, status, null, 14, 5)
    val hi = ConversationItem.Message("1", "Hi all!", null, "Olena", 14, 4)
    val messages = listOf(
        hi.copy(reactions = listOf(ReactionUi("👍", 2, isMine = true), ReactionUi("😂", 1, isMine = false))),
        mine("Hey", MessageStatusUi.Read).copy(quote = QuoteUi("Olena", "Hi all!", isDeleted = false)),
        mine("Shall we take the train at nine, or is that too early for everyone?", MessageStatusUi.Sent)
            .copy(isEdited = true),
        mine("Tickets are cheaper today", MessageStatusUi.Sending),
        mine("Hello?", MessageStatusUi.Failed),
        hi.copy(text = "", isDeleted = true),
        hi.copy(money = previewRequest.copy(canAnswer = true)),
        mine("", MessageStatusUi.Read).copy(money = previewRequest.copy(canCancel = true)),
        mine("", MessageStatusUi.Sent)
            .copy(money = MoneyUi.Known("2", MoneyKindUi.Transfer, "₴ 350,00", MoneyStatusUi.Completed)),
        hi.copy(money = MoneyUi.Unknown),
    )
    Column(verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) {
        messages.forEach {
            MessageBubble(it, it.authorName, onRetry = {}, onMenu = {}, onMoneyIntent = {}, onReaction = {})
        }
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
