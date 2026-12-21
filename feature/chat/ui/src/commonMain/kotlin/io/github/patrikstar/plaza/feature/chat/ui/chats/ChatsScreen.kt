package io.github.patrikstar.plaza.feature.chat.ui.chats

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.CountBadge
import io.github.patrikstar.plaza.core.designsystem.component.InitialAvatar
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.chat.presentation.ChatDay
import io.github.patrikstar.plaza.feature.chat.presentation.MessageStatusUi
import io.github.patrikstar.plaza.feature.chat.presentation.chats.ChatItem
import io.github.patrikstar.plaza.feature.chat.presentation.chats.ChatsIntent
import io.github.patrikstar.plaza.feature.chat.presentation.chats.ChatsUiState
import io.github.patrikstar.plaza.feature.chat.presentation.chats.ChatsViewModel
import io.github.patrikstar.plaza.feature.chat.presentation.chats.LastMessage
import io.github.patrikstar.plaza.feature.chat.ui.StatusIcon
import io.github.patrikstar.plaza.feature.chat.ui.lastMessageTime
import io.github.patrikstar.plaza.feature.chat.ui.moneySummary
import io.github.patrikstar.plaza.feature.chat.ui.resources.Res
import io.github.patrikstar.plaza.feature.chat.ui.resources.chats_empty_body
import io.github.patrikstar.plaza.feature.chat.ui.resources.chats_empty_title
import io.github.patrikstar.plaza.feature.chat.ui.resources.chats_go_offline
import io.github.patrikstar.plaza.feature.chat.ui.resources.chats_go_online
import io.github.patrikstar.plaza.feature.chat.ui.resources.chats_last_message
import io.github.patrikstar.plaza.feature.chat.ui.resources.chats_loading
import io.github.patrikstar.plaza.feature.chat.ui.resources.chats_menu
import io.github.patrikstar.plaza.feature.chat.ui.resources.chats_new
import io.github.patrikstar.plaza.feature.chat.ui.resources.chats_no_messages
import io.github.patrikstar.plaza.feature.chat.ui.resources.chats_offline
import io.github.patrikstar.plaza.feature.chat.ui.resources.chats_open
import io.github.patrikstar.plaza.feature.chat.ui.resources.chats_title
import io.github.patrikstar.plaza.feature.chat.ui.resources.ic_more
import io.github.patrikstar.plaza.feature.chat.ui.resources.message_deleted
import io.github.patrikstar.plaza.feature.chat.ui.resources.you
import io.github.patrikstar.plaza.feature.chat.ui.typingText
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
public fun ChatsRoute(
    modifier: Modifier = Modifier,
    viewModel: ChatsViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    ChatsScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun ChatsScreen(
    state: ChatsUiState,
    onIntent: (ChatsIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.chats_title),
        modifier = modifier,
        onBack = { onIntent(ChatsIntent.BackClicked) },
        actions = { DemoMenu(state.isOnline, onOnlineChange = { onIntent(ChatsIntent.OnlineChanged(it)) }) },
        floatingActionButton = {
            if (!state.isLoading) {
                PlazaButton(
                    text = stringResource(Res.string.chats_new),
                    onClick = { onIntent(ChatsIntent.NewChatClicked) },
                )
            }
        },
    ) { contentPadding ->
        when {
            state.isLoading -> LoadingPlaceholder(stringResource(Res.string.chats_loading), contentPadding) {
                repeat(4) { SkeletonCard(SkeletonRowLines) }
            }
            state.isEmpty -> StateMessage(
                title = stringResource(Res.string.chats_empty_title),
                body = stringResource(Res.string.chats_empty_body),
                contentPadding = contentPadding,
            )
            else -> ChatList(state, onIntent, contentPadding)
        }
    }
}

/** The simulated connection's switch (ADR-031): shows the outbox at work without airplane mode. */
@Composable
private fun DemoMenu(isOnline: Boolean, onOnlineChange: (Boolean) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    IconButton(onClick = { isOpen = true }) {
        Icon(painterResource(Res.drawable.ic_more), stringResource(Res.string.chats_menu))
    }
    DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
        DropdownMenuItem(
            text = {
                Text(stringResource(if (isOnline) Res.string.chats_go_offline else Res.string.chats_go_online))
            },
            onClick = {
                isOpen = false
                onOnlineChange(!isOnline)
            },
        )
    }
}

@Composable
private fun ChatList(state: ChatsUiState, onIntent: (ChatsIntent) -> Unit, contentPadding: PaddingValues) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = contentPadding.calculateStartPadding(LayoutDirection.Ltr),
            top = contentPadding.calculateTopPadding(),
            end = contentPadding.calculateEndPadding(LayoutDirection.Ltr),
            bottom = contentPadding.calculateBottomPadding() + FabHeightWithMargin,
        ),
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
    ) {
        if (!state.isOnline) {
            item(key = "offline") {
                Text(
                    text = stringResource(Res.string.chats_offline),
                    style = PlazaTheme.typography.caption,
                    color = PlazaTheme.colors.textSecondary,
                )
            }
        }
        items(state.chats, key = { it.id }) { chat ->
            ChatRow(chat, onClick = { onIntent(ChatsIntent.ChatClicked(chat.id)) })
        }
    }
}

private val FabHeightWithMargin = 80.dp

@Composable
private fun ChatRow(chat: ChatItem, onClick: () -> Unit) {
    PlazaCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PlazaRadius.lg))
            .clickable(onClickLabel = stringResource(Res.string.chats_open), onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
        ) {
            InitialAvatar(chat.title, size = 44.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(chat.title, style = PlazaTheme.typography.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = previewText(chat),
                    style = PlazaTheme.typography.caption,
                    color = PlazaTheme.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xxs),
            ) {
                chat.lastMessage?.let { TimeAndStatus(it) }
                CountBadge(chat.unreadCount)
            }
        }
    }
}

@Composable
private fun TimeAndStatus(message: LastMessage) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xxs),
    ) {
        message.myStatus?.let { status ->
            val isFailed = status == MessageStatusUi.Failed
            StatusIcon(
                status = status,
                tint = if (isFailed) MaterialTheme.colorScheme.error else PlazaTheme.colors.textSecondary,
            )
        }
        Text(
            text = lastMessageTime(message.day, message.hour, message.minute),
            style = PlazaTheme.typography.caption,
            color = PlazaTheme.colors.textSecondary,
        )
    }
}

/** "typing…", "You: See you there", in a group "Olena: Hi all". */
@Composable
private fun previewText(chat: ChatItem): String {
    typingText(chat.typing, chat.isGroup)?.let { return it }
    val message = chat.lastMessage ?: return stringResource(Res.string.chats_no_messages)
    val text = when {
        message.isDeleted -> stringResource(Res.string.message_deleted)
        else -> message.money?.let { moneySummary(it) } ?: message.text
    }
    val author = if (message.myStatus != null) stringResource(Res.string.you) else message.authorName
    return if (author == null) text else stringResource(Res.string.chats_last_message, author, text)
}

private val previewToday = ChatDay(2026, 12, 21, isToday = true, isYesterday = false)
private val previewYesterday = ChatDay(2026, 12, 20, isToday = false, isYesterday = true)

private val previewState = ChatsUiState(
    isLoading = false,
    chats = listOf(
        ChatItem("1", "Kateryna", false, LastMessage("The parcel is here!", null, null, previewToday, 14, 5), 2),
        ChatItem("2", "Weekend in Lviv", true, null, 0, typing = listOf("Olena")),
        ChatItem(
            "3",
            "Marta",
            false,
            LastMessage("One o’clock, the usual place", MessageStatusUi.Read, null, previewYesterday, 9, 0),
            0,
        ),
        ChatItem(
            "4",
            "Danylo",
            false,
            LastMessage("Same time next week?", MessageStatusUi.Failed, null, previewYesterday, 9, 0),
            0,
        ),
        ChatItem("5", "Flat on Khreshchatyk", true, null, 0),
    ),
)

@Preview
@Composable
private fun ChatsDarkPreview() {
    PlazaTheme(darkTheme = true) { ChatsScreen(previewState, onIntent = {}) }
}

@Preview
@Composable
private fun ChatsOfflineLightPreview() {
    PlazaTheme(darkTheme = false) { ChatsScreen(previewState.copy(isOnline = false), onIntent = {}) }
}

@Preview
@Composable
private fun ChatsLoadingPreview() {
    PlazaTheme(darkTheme = true) { ChatsScreen(ChatsUiState(), onIntent = {}) }
}
