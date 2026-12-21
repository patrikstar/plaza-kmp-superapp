package io.github.patrikstar.plaza.feature.chat.presentation.chats

import io.github.patrikstar.plaza.feature.chat.presentation.ChatDay
import io.github.patrikstar.plaza.feature.chat.presentation.MessageStatusUi
import io.github.patrikstar.plaza.feature.chat.presentation.MoneyUi

/** @property isOnline the demo switch: off, messages wait in the outbox. */
public data class ChatsUiState(
    val isLoading: Boolean = true,
    val chats: List<ChatItem> = emptyList(),
    val isOnline: Boolean = true,
) {
    val isEmpty: Boolean get() = !isLoading && chats.isEmpty()
}

/**
 * @property lastMessage `null` in a group nobody wrote in yet.
 * @property typing names of the people writing right now; shown instead of the last message.
 */
public data class ChatItem(
    val id: String,
    val title: String,
    val isGroup: Boolean,
    val lastMessage: LastMessage?,
    val unreadCount: Int,
    val typing: List<String> = emptyList(),
)

/**
 * @property text empty when [isDeleted], and with [money].
 * @property myStatus `null` when somebody else wrote it.
 * @property authorName who wrote it; in groups only, `null` for me.
 */
public data class LastMessage(
    val text: String,
    val myStatus: MessageStatusUi?,
    val authorName: String?,
    val day: ChatDay,
    val hour: Int,
    val minute: Int,
    val isDeleted: Boolean = false,
    val money: MoneyUi? = null,
)

public sealed interface ChatsIntent {
    public data class ChatClicked(val id: String) : ChatsIntent

    public data object NewChatClicked : ChatsIntent

    public data class OnlineChanged(val isOnline: Boolean) : ChatsIntent

    public data object BackClicked : ChatsIntent
}

public sealed interface ChatsEffect
