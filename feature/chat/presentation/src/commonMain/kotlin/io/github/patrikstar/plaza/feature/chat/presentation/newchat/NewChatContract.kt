package io.github.patrikstar.plaza.feature.chat.presentation.newchat

public data class NewChatUiState(
    val isLoading: Boolean = true,
    val contacts: List<ContactItem> = emptyList(),
)

/** @property groupName a Split group they are in, to tell namesakes apart; `null` for the demo contacts. */
public data class ContactItem(val id: String, val name: String, val groupName: String?)

public sealed interface NewChatIntent {
    public data class ContactClicked(val id: String) : NewChatIntent

    public data object CancelClicked : NewChatIntent
}

public sealed interface NewChatEffect
