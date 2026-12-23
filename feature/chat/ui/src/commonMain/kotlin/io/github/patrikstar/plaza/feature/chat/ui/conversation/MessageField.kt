package io.github.patrikstar.plaza.feature.chat.ui.conversation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.designsystem.window.LocalScreensGuard
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.ConversationIntent
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.ConversationUiState
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.Draft
import io.github.patrikstar.plaza.feature.chat.ui.moneySummary
import io.github.patrikstar.plaza.feature.chat.ui.resources.Res
import io.github.patrikstar.plaza.feature.chat.ui.resources.conversation_input
import io.github.patrikstar.plaza.feature.chat.ui.resources.conversation_save
import io.github.patrikstar.plaza.feature.chat.ui.resources.conversation_send
import io.github.patrikstar.plaza.feature.chat.ui.resources.draft_cancel
import io.github.patrikstar.plaza.feature.chat.ui.resources.draft_edit
import io.github.patrikstar.plaza.feature.chat.ui.resources.draft_reply
import io.github.patrikstar.plaza.feature.chat.ui.resources.draft_reply_me
import io.github.patrikstar.plaza.feature.chat.ui.resources.ic_add
import io.github.patrikstar.plaza.feature.chat.ui.resources.ic_cancel
import io.github.patrikstar.plaza.feature.chat.ui.resources.ic_save
import io.github.patrikstar.plaza.feature.chat.ui.resources.ic_send
import io.github.patrikstar.plaza.feature.chat.ui.resources.money_open
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Where I write; stays above the keyboard. Enter makes a new line, as in a message it should. Above it, the message I
 * answer or change; next to it, money, when I write with one person.
 */
@Composable
internal fun MessageField(state: ConversationUiState, onIntent: (ConversationIntent) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PlazaTheme.colors.bgCanvas)
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .padding(horizontal = PlazaSpacing.md, vertical = PlazaSpacing.xs),
    ) {
        state.draft?.let { DraftRow(it, onCancel = { onIntent(ConversationIntent.DraftCancelled) }) }
        InputRow(state, onIntent)
    }
}

@Composable
private fun DraftRow(draft: Draft, onCancel: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                text = when (draft) {
                    is Draft.Edit -> stringResource(Res.string.draft_edit)
                    is Draft.Reply -> draft.authorName?.let { stringResource(Res.string.draft_reply, it) }
                        ?: stringResource(Res.string.draft_reply_me)
                },
                style = PlazaTheme.typography.label,
                color = PlazaTheme.colors.textPrimary,
            )
            Text(
                text = (draft as? Draft.Reply)?.money?.let { moneySummary(it) } ?: draft.text,
                style = PlazaTheme.typography.caption,
                color = PlazaTheme.colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onCancel) {
            Icon(painterResource(Res.drawable.ic_cancel), stringResource(Res.string.draft_cancel))
        }
    }
}

@Composable
private fun InputRow(state: ConversationUiState, onIntent: (ConversationIntent) -> Unit) {
    val focus = remember { FocusRequester() }
    val draftId = state.draft?.messageId
    // Another draft, another text: the cursor goes to its end. In between, only the field knows where the cursor is.
    var field by remember(draftId) { mutableStateOf(TextFieldValue(state.input, TextRange(state.input.length))) }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(draftId) {
        if (draftId == null) return@LaunchedEffect
        focus.requestFocus()
        // A field that already has the focus doesn't bring the keyboard back by itself.
        keyboard?.show()
    }
    val isEdit = state.draft is Draft.Edit
    val guard = LocalScreensGuard.current
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
    ) {
        if (state.canUseMoney) {
            IconButton(
                onClick = { onIntent(ConversationIntent.MoneyClicked) },
                modifier = Modifier.padding(bottom = PlazaSpacing.xxs),
            ) {
                Icon(painterResource(Res.drawable.ic_add), stringResource(Res.string.money_open))
            }
        }
        OutlinedTextField(
            value = field.copy(text = state.input),
            onValueChange = {
                guard.onUserAction()
                field = it
                if (it.text != state.input) onIntent(ConversationIntent.InputChanged(it.text))
            },
            placeholder = { Text(stringResource(Res.string.conversation_input), style = PlazaTheme.typography.body) },
            textStyle = PlazaTheme.typography.body,
            shape = RoundedCornerShape(PlazaRadius.lg),
            maxLines = MAX_LINES,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.weight(1f).focusRequester(focus),
        )
        FilledIconButton(
            onClick = { onIntent(ConversationIntent.SendClicked) },
            enabled = state.canSend,
            // Centered on a one-line field, at the bottom of a taller one.
            modifier = Modifier.padding(bottom = PlazaSpacing.xxs),
        ) {
            Icon(
                painter = painterResource(if (isEdit) Res.drawable.ic_save else Res.drawable.ic_send),
                contentDescription = stringResource(
                    if (isEdit) Res.string.conversation_save else Res.string.conversation_send,
                ),
            )
        }
    }
}

private const val MAX_LINES = 5

@Preview
@Composable
private fun MessageFieldPreview() {
    PlazaTheme(darkTheme = true) {
        MessageField(ConversationUiState(isLoading = false, input = "See you at nine"), onIntent = {})
    }
}

@Preview
@Composable
private fun MessageFieldReplyPreview() {
    val state = ConversationUiState(
        isLoading = false,
        input = "Nine it is",
        draft = Draft.Reply("1", "Olena", "Shall we take the train at nine?"),
    )
    PlazaTheme(darkTheme = false) { MessageField(state, onIntent = {}) }
}
