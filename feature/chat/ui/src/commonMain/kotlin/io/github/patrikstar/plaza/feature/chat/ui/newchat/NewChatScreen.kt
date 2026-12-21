package io.github.patrikstar.plaza.feature.chat.ui.newchat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.InitialAvatar
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSheetHeader
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.chat.presentation.newchat.ContactItem
import io.github.patrikstar.plaza.feature.chat.presentation.newchat.NewChatIntent
import io.github.patrikstar.plaza.feature.chat.presentation.newchat.NewChatUiState
import io.github.patrikstar.plaza.feature.chat.presentation.newchat.NewChatViewModel
import io.github.patrikstar.plaza.feature.chat.ui.resources.Res
import io.github.patrikstar.plaza.feature.chat.ui.resources.chats_open
import io.github.patrikstar.plaza.feature.chat.ui.resources.new_chat_loading
import io.github.patrikstar.plaza.feature.chat.ui.resources.new_chat_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Rendered inside the shell's bottom sheet (ADR-018); a tap on a person picks them, so there's no confirm action. */
@Composable
public fun NewChatRoute(
    modifier: Modifier = Modifier,
    viewModel: NewChatViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    NewChatScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun NewChatScreen(
    state: NewChatUiState,
    onIntent: (NewChatIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        PlazaSheetHeader(
            title = stringResource(Res.string.new_chat_title),
            onCancel = { onIntent(NewChatIntent.CancelClicked) },
            confirmText = null,
        )
        if (state.isLoading) {
            Box(Modifier.heightIn(min = 240.dp)) {
                LoadingPlaceholder(stringResource(Res.string.new_chat_loading), PaddingValues(PlazaSpacing.md)) {
                    repeat(3) { SkeletonCard(SkeletonRowLines) }
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = PlazaSpacing.lg)) {
                items(state.contacts, key = { it.id }) { contact ->
                    ContactRow(contact, onClick = { onIntent(NewChatIntent.ContactClicked(contact.id)) })
                }
            }
        }
    }
}

@Composable
private fun ContactRow(contact: ContactItem, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(Res.string.chats_open), onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = PlazaSpacing.md, vertical = PlazaSpacing.xs),
    ) {
        InitialAvatar(contact.name)
        Column {
            Text(contact.name, style = PlazaTheme.typography.body, color = PlazaTheme.colors.textPrimary)
            contact.groupName?.let {
                Text(it, style = PlazaTheme.typography.caption, color = PlazaTheme.colors.textSecondary)
            }
        }
    }
}

@Preview
@Composable
private fun NewChatPreview() {
    PlazaTheme(darkTheme = true) {
        NewChatScreen(
            state = NewChatUiState(
                isLoading = false,
                contacts = listOf(
                    ContactItem("1", "Marta Shevchenko", null),
                    ContactItem("2", "Olena", "Weekend in Lviv"),
                ),
            ),
            onIntent = {},
        )
    }
}
