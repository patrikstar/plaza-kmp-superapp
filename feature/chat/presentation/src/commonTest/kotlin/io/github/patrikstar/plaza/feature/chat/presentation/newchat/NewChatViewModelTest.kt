package io.github.patrikstar.plaza.feature.chat.presentation.newchat

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.chat.domain.Contact
import io.github.patrikstar.plaza.feature.chat.domain.ContactId
import io.github.patrikstar.plaza.feature.chat.presentation.navigation.ChatRoute
import io.github.patrikstar.plaza.feature.chat.presentation.testing.FakeChatRepository
import kotlin.test.Test
import kotlin.test.assertEquals

class NewChatViewModelTest : MainDispatcherTest() {

    private val repository = FakeChatRepository().apply {
        contacts.value = listOf(Contact(ContactId("olena"), "Olena", "Weekend in Lviv"))
    }
    private val navigator = Navigator(ChatRoute.Chats).apply { navigate(ChatRoute.NewChat) }

    @Test
    fun aPickedPersonsChatReplacesTheSheet() {
        val viewModel = NewChatViewModel(repository, navigator)
        assertEquals(listOf(ContactItem("olena", "Olena", "Weekend in Lviv")), viewModel.state.value.contacts)

        viewModel.onIntent(NewChatIntent.ContactClicked("olena"))

        assertEquals(listOf(ChatRoute.Chats, ChatRoute.Conversation("direct:olena")), navigator.backStack.value)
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
