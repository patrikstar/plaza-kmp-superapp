package io.github.patrikstar.plaza.feature.chat.presentation.conversation

import io.github.patrikstar.plaza.feature.chat.presentation.ChatDay
import io.github.patrikstar.plaza.feature.chat.presentation.MessageStatusUi

/**
 * The messages are paged separately (`ConversationViewModel.messages`).
 *
 * @property participants everyone but me; shown under a group's title.
 * @property typing names of the people writing right now.
 */
public data class ConversationUiState(
    val isLoading: Boolean = true,
    val title: String = "",
    val isGroup: Boolean = false,
    val participants: List<String> = emptyList(),
    val typing: List<String> = emptyList(),
    val isOnline: Boolean = true,
    val input: String = "",
) {
    val canSend: Boolean get() = !isLoading && input.isNotBlank()
}

/** A row of the conversation, newest first: a day's messages, then that day's header. [key] is stable for the list. */
public sealed interface ConversationItem {
    public val key: String

    public data class DayHeader(val day: ChatDay) : ConversationItem {
        override val key: String get() = "day-${day.year}-${day.month}-${day.day}"
    }

    /**
     * @property myStatus `null` when somebody else wrote it.
     * @property authorName `null` for me.
     */
    public data class Message(
        val id: String,
        val text: String,
        val myStatus: MessageStatusUi?,
        val authorName: String?,
        val hour: Int,
        val minute: Int,
    ) : ConversationItem {
        override val key: String get() = id

        val isMine: Boolean get() = myStatus != null
    }
}

public sealed interface ConversationIntent {
    /** The user sees the conversation, or no longer does (another screen, another app): only seen messages are read. */
    public data class VisibilityChanged(val isVisible: Boolean) : ConversationIntent

    public data class InputChanged(val text: String) : ConversationIntent

    public data object SendClicked : ConversationIntent

    /** Sends a failed message again. */
    public data class RetryClicked(val messageId: String) : ConversationIntent

    public data object BackClicked : ConversationIntent
}

public sealed interface ConversationEffect
