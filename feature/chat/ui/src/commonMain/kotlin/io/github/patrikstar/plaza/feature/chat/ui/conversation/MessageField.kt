package io.github.patrikstar.plaza.feature.chat.ui.conversation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.ConversationIntent
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.ConversationUiState
import io.github.patrikstar.plaza.feature.chat.ui.resources.Res
import io.github.patrikstar.plaza.feature.chat.ui.resources.conversation_input
import io.github.patrikstar.plaza.feature.chat.ui.resources.conversation_send
import io.github.patrikstar.plaza.feature.chat.ui.resources.ic_send
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Where I write; stays above the keyboard. Enter makes a new line, as in a message it should. */
@Composable
internal fun MessageField(state: ConversationUiState, onIntent: (ConversationIntent) -> Unit) {
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        modifier = Modifier
            .fillMaxWidth()
            .background(PlazaTheme.colors.bgCanvas)
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .padding(horizontal = PlazaSpacing.md, vertical = PlazaSpacing.xs),
    ) {
        OutlinedTextField(
            value = state.input,
            onValueChange = { onIntent(ConversationIntent.InputChanged(it)) },
            placeholder = { Text(stringResource(Res.string.conversation_input), style = PlazaTheme.typography.body) },
            textStyle = PlazaTheme.typography.body,
            shape = RoundedCornerShape(PlazaRadius.lg),
            maxLines = MAX_LINES,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.weight(1f),
        )
        FilledIconButton(
            onClick = { onIntent(ConversationIntent.SendClicked) },
            enabled = state.canSend,
            // Centered on a one-line field, at the bottom of a taller one.
            modifier = Modifier.padding(bottom = PlazaSpacing.xxs),
        ) {
            Icon(painterResource(Res.drawable.ic_send), stringResource(Res.string.conversation_send))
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
