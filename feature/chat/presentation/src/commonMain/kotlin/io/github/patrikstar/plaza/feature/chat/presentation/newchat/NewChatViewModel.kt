package io.github.patrikstar.plaza.feature.chat.presentation.newchat

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.chat.domain.ChatErrorCodes
import io.github.patrikstar.plaza.feature.chat.domain.ChatRepository
import io.github.patrikstar.plaza.feature.chat.domain.ContactId
import io.github.patrikstar.plaza.feature.chat.domain.ConversationId
import io.github.patrikstar.plaza.feature.chat.presentation.navigation.ChatRoute

/**
 * Picks a person, or adds one by their email (ADR-035); their conversation takes this sheet's place, so Back returns to
 * the list.
 */
public class NewChatViewModel internal constructor(
    private val repository: ChatRepository,
    private val navigator: Navigator,
) : MviViewModel<NewChatUiState, NewChatIntent, NewChatEffect>(NewChatUiState()) {

    init {
        repository.observeContacts().observeScreenContent(
            onBack = { navigator.back() },
            onValue = { contacts ->
                reduce {
                    copy(isLoading = false, contacts = contacts.map { ContactItem(it.id.value, it.name, it.email) })
                }
            },
        )
    }

    override fun onIntent(intent: NewChatIntent) {
        when (intent) {
            is NewChatIntent.EmailChanged -> reduce { copy(email = intent.email, emailError = null) }
            NewChatIntent.AddClicked -> add(currentState.email)
            is NewChatIntent.ContactClicked -> open(::showError) { repository.openDirectChat(ContactId(intent.id)) }
            NewChatIntent.CancelClicked -> navigator.back()
        }
    }

    private fun add(email: String) {
        val error = validatePersonEmail(email)
        reduce { copy(emailError = error) }
        if (error == null) open(::showAddError) { repository.addPerson(email) }
    }

    private fun showAddError(error: AppError) {
        val emailError = when (error.code) {
            ChatErrorCodes.PERSON_NOT_FOUND -> PersonEmailError.NoAccount
            ChatErrorCodes.PERSON_IS_ME -> PersonEmailError.Me
            else -> return showError(error)
        }
        reduce { copy(emailError = emailError) }
    }

    private fun open(onError: (AppError) -> Unit, find: suspend () -> Outcome<ConversationId>) {
        launchWithLoading {
            find()
                .onSuccess { id ->
                    // A second tap, or the sheet dragged away meanwhile: nothing to replace.
                    if (navigator.current != ChatRoute.NewChat) return@onSuccess
                    navigator.back()
                    navigator.navigate(ChatRoute.Conversation(id.value))
                }
                .onError(onError)
        }
    }
}

/** Only typos: whether somebody has this email is for the server to say. */
private val emailShape = Regex("""[^\s@]+@[^\s@]+\.[^\s@.]+""")

private fun validatePersonEmail(email: String): PersonEmailError? {
    val trimmed = email.trim()
    return when {
        trimmed.isEmpty() -> PersonEmailError.Required
        !emailShape.matches(trimmed) -> PersonEmailError.InvalidFormat
        else -> null
    }
}
