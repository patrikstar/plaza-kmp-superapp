package io.github.patrikstar.plaza.feature.chat.presentation.newchat

import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.chat.domain.ChatRepository
import io.github.patrikstar.plaza.feature.chat.domain.ContactId
import io.github.patrikstar.plaza.feature.chat.presentation.navigation.ChatRoute

/** Picks a person; their conversation takes this sheet's place, so Back returns to the list. */
public class NewChatViewModel internal constructor(
    private val repository: ChatRepository,
    private val navigator: Navigator,
) : MviViewModel<NewChatUiState, NewChatIntent, NewChatEffect>(NewChatUiState()) {

    init {
        repository.observeContacts().observeScreenContent(
            onBack = { navigator.back() },
            onValue = { contacts ->
                reduce { NewChatUiState(false, contacts.map { ContactItem(it.id.value, it.name, it.groupName) }) }
            },
        )
    }

    override fun onIntent(intent: NewChatIntent) {
        when (intent) {
            is NewChatIntent.ContactClicked -> open(ContactId(intent.id))
            NewChatIntent.CancelClicked -> navigator.back()
        }
    }

    private fun open(contact: ContactId) {
        launchWithLoading {
            repository.openDirectChat(contact)
                .onSuccess { id ->
                    // A second tap, or the sheet dragged away meanwhile: nothing to replace.
                    if (navigator.current != ChatRoute.NewChat) return@onSuccess
                    navigator.back()
                    navigator.navigate(ChatRoute.Conversation(id.value))
                }
                .onError(::showError)
        }
    }
}
