package io.github.patrikstar.plaza.feature.chat.presentation.newchat

/**
 * @property email of the person to add, as typed.
 * @property contacts everyone I can write to already.
 */
public data class NewChatUiState(
    val isLoading: Boolean = true,
    val email: String = "",
    val emailError: PersonEmailError? = null,
    val contacts: List<ContactItem> = emptyList(),
)

/** Why nobody was added. */
public enum class PersonEmailError {
    Required,
    InvalidFormat,

    /** Nobody has an account with it. */
    NoAccount,

    /** It is my own. */
    Me,
}

/** @property email tells namesakes apart; `null` for people I met elsewhere in Plaza. */
public data class ContactItem(val id: String, val name: String, val email: String?)

public sealed interface NewChatIntent {
    public data class EmailChanged(val email: String) : NewChatIntent

    /** Finds the person by the typed email and opens the chat with them. */
    public data object AddClicked : NewChatIntent

    public data class ContactClicked(val id: String) : NewChatIntent

    public data object CancelClicked : NewChatIntent
}

public sealed interface NewChatEffect
