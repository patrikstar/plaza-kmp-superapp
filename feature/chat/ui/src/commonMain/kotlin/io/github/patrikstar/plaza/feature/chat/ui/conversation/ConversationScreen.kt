package io.github.patrikstar.plaza.feature.chat.ui.conversation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.overlay.ConfirmDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.ConversationDialog
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.ConversationIntent
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.ConversationItem
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.ConversationUiState
import io.github.patrikstar.plaza.feature.chat.presentation.conversation.ConversationViewModel
import io.github.patrikstar.plaza.feature.chat.ui.dayText
import io.github.patrikstar.plaza.feature.chat.ui.resources.Res
import io.github.patrikstar.plaza.feature.chat.ui.resources.conversation_empty_body
import io.github.patrikstar.plaza.feature.chat.ui.resources.conversation_empty_title
import io.github.patrikstar.plaza.feature.chat.ui.resources.conversation_error
import io.github.patrikstar.plaza.feature.chat.ui.resources.conversation_loading
import io.github.patrikstar.plaza.feature.chat.ui.resources.conversation_offline
import io.github.patrikstar.plaza.feature.chat.ui.resources.ic_chat
import io.github.patrikstar.plaza.feature.chat.ui.resources.message_delete
import io.github.patrikstar.plaza.feature.chat.ui.resources.message_delete_body
import io.github.patrikstar.plaza.feature.chat.ui.resources.message_delete_title
import io.github.patrikstar.plaza.feature.chat.ui.typingText
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
public fun ConversationRoute(
    conversationId: String,
    modifier: Modifier = Modifier,
    viewModel: ConversationViewModel = koinViewModel(key = conversationId) { parametersOf(conversationId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()
    val messages = viewModel.messages.collectAsLazyPagingItems()

    LifecycleResumeEffect(viewModel) {
        viewModel.onIntent(ConversationIntent.VisibilityChanged(true))
        onPauseOrDispose { viewModel.onIntent(ConversationIntent.VisibilityChanged(false)) }
    }
    ConversationScreen(state = state, messages = messages, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(
        overlays,
        onDismiss = viewModel::onDialogDismissed,
        onAction = viewModel::onDialogAction,
        featureDialog = { dialog, onDismiss ->
            when (dialog) {
                is ConversationDialog.ConfirmDelete -> ConfirmDialog(
                    title = stringResource(Res.string.message_delete_title),
                    body = stringResource(Res.string.message_delete_body),
                    confirmText = stringResource(Res.string.message_delete),
                    onConfirm = { viewModel.onIntent(ConversationIntent.DeleteConfirmed(dialog.messageId)) },
                    onDismiss = onDismiss,
                    isDestructive = true,
                )
            }
        },
    )
}

@Composable
internal fun ConversationScreen(
    state: ConversationUiState,
    messages: LazyPagingItems<ConversationItem>,
    onIntent: (ConversationIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = state.title,
        subtitle = subtitleText(state),
        appBar = PlazaAppBar.Centered,
        modifier = modifier,
        onBack = { onIntent(ConversationIntent.BackClicked) },
        bottomBar = { if (!state.isLoading) MessageField(state, onIntent) },
    ) { contentPadding ->
        val refresh = messages.loadState.refresh
        when {
            state.isLoading || (refresh is LoadState.Loading && messages.itemCount == 0) ->
                LoadingPlaceholder(stringResource(Res.string.conversation_loading), contentPadding) {
                    repeat(5) { SkeletonCard(SkeletonRowLines) }
                }
            refresh is LoadState.Error && messages.itemCount == 0 ->
                Box(Modifier.fillMaxSize().padding(contentPadding), contentAlignment = Alignment.Center) {
                    LoadError(onRetry = messages::retry)
                }
            messages.itemCount == 0 && messages.loadState.append.endOfPaginationReached -> StateMessage(
                title = stringResource(Res.string.conversation_empty_title),
                body = stringResource(Res.string.conversation_empty_body),
                contentPadding = contentPadding,
                icon = painterResource(Res.drawable.ic_chat),
            )
            else -> Messages(state.isGroup, messages, onIntent, contentPadding)
        }
    }
    state.menu?.let { MessageMenuSheet(it, onIntent) }
    state.moneyForm?.let { MoneySheet(it, onIntent) }
}

/** What matters most right now: no connection, someone writing, or who is in the group. */
@Composable
private fun subtitleText(state: ConversationUiState): String? = when {
    !state.isOnline -> stringResource(Res.string.conversation_offline)
    state.typing.isNotEmpty() -> typingText(state.typing, state.isGroup)
    state.participants.isNotEmpty() && state.isGroup -> state.participants.joinToString()
    else -> null
}

/** Drawn from the bottom up: the newest message is item 0, and older pages load towards the top. */
@Composable
private fun Messages(
    isGroup: Boolean,
    messages: LazyPagingItems<ConversationItem>,
    onIntent: (ConversationIntent) -> Unit,
    contentPadding: PaddingValues,
) {
    val listState = rememberLazyListState()
    FollowNewest(listState, messages)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        reverseLayout = true,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs, Alignment.Bottom),
    ) {
        items(
            count = messages.itemCount,
            key = messages.itemKey { it.key },
            contentType = messages.itemContentType { it::class.simpleName },
        ) { index ->
            when (val item = messages[index]) {
                is ConversationItem.DayHeader -> DayHeader(dayText(item.day))
                is ConversationItem.Message -> MessageBubble(
                    message = item,
                    authorName = item.authorName?.takeIf { isGroup && messages.startsRun(index, item) },
                    onRetry = { onIntent(ConversationIntent.RetryClicked(item.id)) },
                    onMenu = { onIntent(ConversationIntent.MessageMenuOpened(item)) },
                    onPay = { onIntent(ConversationIntent.PayClicked(item.id)) },
                    onReaction = { emoji -> onIntent(ConversationIntent.ReactionClicked(item, emoji)) },
                )
                null -> Unit
            }
        }
        when (messages.loadState.append) {
            is LoadState.Loading -> item(key = "append-loading") {
                Box(Modifier.fillMaxWidth().padding(PlazaSpacing.md), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is LoadState.Error -> item(key = "append-error") { LoadError(onRetry = messages::retry) }
            is LoadState.NotLoading -> Unit
        }
    }
}

/** The first of several messages by one person: only it carries their name. */
private fun LazyPagingItems<ConversationItem>.startsRun(index: Int, message: ConversationItem.Message): Boolean {
    val older = if (index + 1 < itemCount) peek(index + 1) else null
    return (older as? ConversationItem.Message)?.authorName != message.authorName
}

/**
 * The list keeps its place when a message is added, so it has to be told to follow: always to my own message, and to
 * someone else's only when the newest was in view, not when I'm reading older ones.
 */
@Composable
private fun FollowNewest(listState: LazyListState, messages: LazyPagingItems<ConversationItem>) {
    val newest = if (messages.itemCount > 0) messages.peek(0) as? ConversationItem.Message else null
    var followedId by rememberSaveable { mutableStateOf(newest?.id) }
    LaunchedEffect(newest?.id) {
        if (newest == null || newest.id == followedId) return@LaunchedEffect
        followedId = newest.id
        if (newest.isMine || listState.firstVisibleItemIndex <= NEAR_NEWEST) listState.animateScrollToItem(0)
    }
}

/** The added message itself moves the one that was at the bottom to index 1. */
private const val NEAR_NEWEST = 2

@Composable
private fun DayHeader(text: String) {
    Text(
        text = text,
        style = PlazaTheme.typography.caption,
        color = PlazaTheme.colors.textSecondary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = PlazaSpacing.xs).semantics { heading() },
    )
}

@Composable
private fun LoadError(onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(PlazaSpacing.md), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(Res.string.conversation_error), style = PlazaTheme.typography.body)
        TextButton(onClick = onRetry) { Text(PlazaStrings.retry()) }
    }
}
