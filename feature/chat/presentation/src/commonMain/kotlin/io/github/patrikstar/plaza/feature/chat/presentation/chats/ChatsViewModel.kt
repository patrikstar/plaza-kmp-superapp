package io.github.patrikstar.plaza.feature.chat.presentation.chats

import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.chat.domain.ChatRepository
import io.github.patrikstar.plaza.feature.chat.domain.ConversationSummary
import io.github.patrikstar.plaza.feature.chat.domain.Message
import io.github.patrikstar.plaza.feature.chat.domain.MessageAuthor
import io.github.patrikstar.plaza.feature.chat.presentation.navigation.ChatRoute
import io.github.patrikstar.plaza.feature.chat.presentation.toChatDay
import io.github.patrikstar.plaza.feature.chat.presentation.toUi
import kotlinx.coroutines.flow.combine

/** My conversations, the latest first (ADR-031). */
public class ChatsViewModel internal constructor(
    repository: ChatRepository,
    private val today: Today,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<ChatsUiState, ChatsIntent, ChatsEffect>(ChatsUiState()) {

    init {
        combine(
            repository.observeConversations(),
            repository.observeTyping(),
            repository.observeIsOnline(),
        ) { conversations, typing, isOnline ->
            ChatsUiState(
                isLoading = false,
                chats = conversations.map { it.toItem(typing[it.id].orEmpty()) },
                isOnline = isOnline,
            )
        }.observeScreenContent(
            // A tab: a failed load is shown inline (ADR-017 Amendment 2).
            onBack = null,
            onValue = { state -> reduce { state } },
        )
    }

    override fun onIntent(intent: ChatsIntent) {
        when (intent) {
            is ChatsIntent.ChatClicked -> navigator.navigate(ChatRoute.Conversation(intent.id))
            ChatsIntent.NewChatClicked -> navigator.navigate(ChatRoute.NewChat)
        }
    }

    private fun ConversationSummary.toItem(typing: List<String>) = ChatItem(
        id = id.value,
        title = title,
        isGroup = isGroup,
        lastMessage = lastMessage?.toUi(isGroup),
        unreadCount = unreadCount,
        typing = typing,
    )

    private fun Message.toUi(isGroup: Boolean) = LastMessage(
        text = text,
        myStatus = (author as? MessageAuthor.Me)?.status?.toUi(),
        authorName = (author as? MessageAuthor.Other)?.name?.takeIf { isGroup },
        day = sentAt.date.toChatDay(today()),
        hour = sentAt.hour,
        minute = sentAt.minute,
        isDeleted = isDeleted,
        money = money?.toUi(moneyFormatter),
    )
}
