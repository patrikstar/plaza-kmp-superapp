package io.github.patrikstar.plaza.feature.chat.presentation.chats

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.chat.api.ChatRoute
import io.github.patrikstar.plaza.feature.chat.domain.ChatRepository
import io.github.patrikstar.plaza.feature.chat.domain.ConversationSummary
import io.github.patrikstar.plaza.feature.chat.domain.Message
import io.github.patrikstar.plaza.feature.chat.domain.MessageAuthor
import io.github.patrikstar.plaza.feature.chat.presentation.moneyOf
import io.github.patrikstar.plaza.feature.chat.presentation.toChatDay
import io.github.patrikstar.plaza.feature.chat.presentation.toUi
import io.github.patrikstar.plaza.feature.transfers.api.TransferCards
import io.github.patrikstar.plaza.feature.transfers.api.TransferId
import io.github.patrikstar.plaza.feature.transfers.api.TransferSummary
import kotlinx.coroutines.flow.combine

/** My conversations, the latest first (ADR-031). */
public class ChatsViewModel internal constructor(
    private val repository: ChatRepository,
    transfers: TransferCards,
    private val today: Today,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<ChatsUiState, ChatsIntent, ChatsEffect>(ChatsUiState()) {

    init {
        combine(
            repository.observeConversations(),
            repository.observeTyping(),
            repository.observeIsOnline(),
            transfers.observeAll(),
        ) { conversations, typing, isOnline, transfers ->
            ChatsUiState(
                isLoading = false,
                chats = conversations.map { it.toItem(typing[it.id].orEmpty(), transfers) },
                isOnline = isOnline,
            )
        }.observeScreenContent(
            // A tab: a failed load is shown inline (ADR-017 Amendment 2).
            onBack = null,
            onValue = { state -> reduce { state } },
        )
    }

    override suspend fun refreshContent(): Outcome<Unit> = repository.refresh()

    override fun onIntent(intent: ChatsIntent) {
        when (intent) {
            is ChatsIntent.ChatClicked -> navigator.navigate(ChatRoute.Conversation(intent.id))
            ChatsIntent.NewChatClicked -> navigator.navigate(ChatRoute.NewChat)
        }
    }

    private fun ConversationSummary.toItem(
        typing: List<String>,
        transfers: Map<TransferId, TransferSummary>,
    ) = ChatItem(
        id = id.value,
        title = title,
        isGroup = isGroup,
        lastMessage = lastMessage?.toUi(isGroup, transfers),
        unreadCount = unreadCount,
        typing = typing,
    )

    private fun Message.toUi(isGroup: Boolean, transfers: Map<TransferId, TransferSummary>) = LastMessage(
        text = text,
        myStatus = (author as? MessageAuthor.Me)?.status?.toUi(),
        authorName = (author as? MessageAuthor.Other)?.name?.takeIf { isGroup },
        day = sentAt.date.toChatDay(today()),
        hour = sentAt.hour,
        minute = sentAt.minute,
        isDeleted = isDeleted,
        money = transferId?.let { transfers.moneyOf(it, moneyFormatter) },
    )
}
