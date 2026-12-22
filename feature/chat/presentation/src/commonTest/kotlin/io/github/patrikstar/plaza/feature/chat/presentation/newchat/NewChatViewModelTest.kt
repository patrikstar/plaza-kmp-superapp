package io.github.patrikstar.plaza.feature.chat.presentation.newchat

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.chat.domain.ChatErrorCodes
import io.github.patrikstar.plaza.feature.chat.domain.Contact
import io.github.patrikstar.plaza.feature.chat.domain.ContactId
import io.github.patrikstar.plaza.feature.chat.presentation.navigation.ChatRoute
import io.github.patrikstar.plaza.feature.chat.presentation.testing.FakeChatRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NewChatViewModelTest : MainDispatcherTest() {

    private val repository = FakeChatRepository().apply {
        contacts.value = listOf(Contact(ContactId("olena"), "Olena", "olena@example.com"))
    }
    private val navigator = Navigator(ChatRoute.Chats).apply { navigate(ChatRoute.NewChat) }

    @Test
    fun aPickedPersonsChatReplacesTheSheet() {
        val viewModel = NewChatViewModel(repository, navigator)
        assertEquals(listOf(ContactItem("olena", "Olena", "olena@example.com")), viewModel.state.value.contacts)

        viewModel.onIntent(NewChatIntent.ContactClicked("olena"))

        assertEquals(listOf(ChatRoute.Chats, ChatRoute.Conversation("olena-chat")), navigator.backStack.value)
    }

    @Test
    fun aPersonAddedByEmailOpensTheirChat() {
        val viewModel = NewChatViewModel(repository, navigator)

        viewModel.onIntent(NewChatIntent.EmailChanged("taras@example.com"))
        viewModel.onIntent(NewChatIntent.AddClicked)

        assertEquals(
            listOf(ChatRoute.Chats, ChatRoute.Conversation("taras@example.com-chat")),
            navigator.backStack.value,
        )
    }

    @Test
    fun aWrongEmailIsNotSent() {
        val viewModel = NewChatViewModel(repository, navigator)
        viewModel.onIntent(NewChatIntent.AddClicked)
        assertEquals(PersonEmailError.Required, viewModel.state.value.emailError)

        viewModel.onIntent(NewChatIntent.EmailChanged("taras@example"))
        assertNull(viewModel.state.value.emailError)
        viewModel.onIntent(NewChatIntent.AddClicked)

        assertEquals(PersonEmailError.InvalidFormat, viewModel.state.value.emailError)
        assertTrue(repository.added.isEmpty())
    }

    @Test
    fun theServersAnswerAboutTheEmailIsShownAtTheField() {
        val viewModel = NewChatViewModel(repository, navigator)
        viewModel.onIntent(NewChatIntent.EmailChanged("taras@example.com"))

        val shown = listOf(ChatErrorCodes.PERSON_NOT_FOUND, ChatErrorCodes.PERSON_IS_ME).map { code ->
            repository.failure = AppError(code)
            viewModel.onIntent(NewChatIntent.AddClicked)
            viewModel.state.value.emailError
        }

        assertEquals(listOf<PersonEmailError?>(PersonEmailError.NoAccount, PersonEmailError.Me), shown)
        assertNull(viewModel.overlays.value.dialog)
        assertEquals(ChatRoute.NewChat, navigator.current)
    }

    @Test
    fun aFailureKeepsTheSheetOpen() {
        repository.failure = AppError("boom")
        val viewModel = NewChatViewModel(repository, navigator)

        viewModel.onIntent(NewChatIntent.ContactClicked("olena"))

        assertEquals(ChatRoute.NewChat, navigator.current)
        assertEquals(ScreenDialog.GeneralError, viewModel.overlays.value.dialog)
    }
}
