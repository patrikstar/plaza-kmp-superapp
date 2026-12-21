package io.github.patrikstar.plaza.feature.chat.ui.conversation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.chat.presentation.MessageStatusUi
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.ConversationIntent
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.ConversationItem
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.MessageMenu
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.ReactionChoice
import io.github.patrikstar.plaza.feature.chat.ui.resources.Res
import io.github.patrikstar.plaza.feature.chat.ui.resources.ic_delete
import io.github.patrikstar.plaza.feature.chat.ui.resources.ic_edit
import io.github.patrikstar.plaza.feature.chat.ui.resources.ic_reply
import io.github.patrikstar.plaza.feature.chat.ui.resources.message_delete
import io.github.patrikstar.plaza.feature.chat.ui.resources.message_edit
import io.github.patrikstar.plaza.feature.chat.ui.resources.message_react
import io.github.patrikstar.plaza.feature.chat.ui.resources.message_reply
import io.github.patrikstar.plaza.feature.chat.ui.resources.message_unreact
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** What a long press on a message opens. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MessageMenuSheet(menu: MessageMenu, onIntent: (ConversationIntent) -> Unit) {
    val sheet = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = { onIntent(ConversationIntent.MessageMenuDismissed) },
        sheetState = sheet,
        containerColor = PlazaTheme.colors.surfaceDefault,
        contentColor = PlazaTheme.colors.textPrimary,
    ) {
        // Slides away first: every choice also closes the menu.
        MenuContent(menu, onIntent = { scope.launch { sheet.hide() }.invokeOnCompletion { _ -> onIntent(it) } })
    }
}

@Composable
private fun MenuContent(menu: MessageMenu, onIntent: (ConversationIntent) -> Unit) {
    val message = menu.message
    Column(Modifier.fillMaxWidth().padding(bottom = PlazaSpacing.md)) {
        if (menu.reactions.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PlazaSpacing.md)
                    .padding(bottom = PlazaSpacing.xs),
            ) {
                menu.reactions.forEach { choice ->
                    ReactionButton(choice) { onIntent(ConversationIntent.ReactionClicked(message, choice.emoji)) }
                }
            }
        }
        if (message.canReply) {
            Action(Res.drawable.ic_reply, Res.string.message_reply) {
                onIntent(ConversationIntent.ReplyClicked(message))
            }
        }
        if (message.canChange) {
            Action(Res.drawable.ic_edit, Res.string.message_edit) { onIntent(ConversationIntent.EditClicked(message)) }
            Action(Res.drawable.ic_delete, Res.string.message_delete, MaterialTheme.colorScheme.error) {
                onIntent(ConversationIntent.DeleteClicked(message.id))
            }
        }
    }
}

@Composable
private fun ReactionButton(choice: ReactionChoice, onClick: () -> Unit) {
    val label = if (choice.isMine) Res.string.message_unreact else Res.string.message_react
    val description = stringResource(label, choice.emoji)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (choice.isMine) PlazaTheme.colors.borderSubtle else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Text(
            choice.emoji,
            fontSize = 26.sp,
            modifier = Modifier.clearAndSetSemantics {
                contentDescription = description
            },
        )
    }
}

@Composable
private fun Action(
    icon: DrawableResource,
    text: StringResource,
    color: Color = PlazaTheme.colors.textPrimary,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.md),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = PlazaSpacing.md),
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = color)
        Text(stringResource(text), style = PlazaTheme.typography.body, color = color)
    }
}

@Preview
@Composable
private fun MessageMenuPreview() {
    val message = ConversationItem.Message(
        "1", "Nine?", MessageStatusUi.Read, null, 9, 0, canReply = true, canReact = true, canChange = true,
    )
    val reactions = listOf("👍", "❤️", "😂", "😮", "😢", "🙏").map { ReactionChoice(it, isMine = it == "👍") }
    PlazaTheme(darkTheme = true) { MenuContent(MessageMenu(message, reactions), onIntent = {}) }
}
