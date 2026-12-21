package io.github.patrikstar.plaza.feature.chat.presentation.chats

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.chat.domain.ConversationId
import io.github.patrikstar.plaza.feature.chat.domain.ConversationSummary
import io.github.patrikstar.plaza.feature.chat.domain.MessageAuthor
import io.github.patrikstar.plaza.feature.chat.presentation.MessageStatusUi
import io.github.patrikstar.plaza.feature.chat.presentation.navigation.ChatRoute
import io.github.patrikstar.plaza.feature.chat.presentation.testing.FakeChatRepository
import io.github.patrikstar.plaza.feature.chat.presentation.testing.FakeConnection
import io.github.patrikstar.plaza.feature.chat.presentation.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.feature.chat.presentation.testing.ME
import io.github.patrikstar.plaza.feature.chat.presentation.testing.OLENA
import io.github.patrikstar.plaza.feature.chat.presentation.testing.TODAY
import io.github.patrikstar.plaza.feature.chat.presentation.testing.message
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDateTime

class ChatsViewModelTest : MainDispatcherTest() {

    private val repository = FakeChatRepository()
    private val connection = FakeConnection()
    private val navigator = Navigator(ChatRoute.Chats)

    private fun viewModel() = ChatsViewModel(repository, connection, { TODAY }, FakeMoneyFormatter, navigator)

    private fun summary(id: String, isGroup: Boolean, author: MessageAuthor?) = ConversationSummary(
        id = ConversationId(id),
        title = id,
        isGroup = isGroup,
        lastMessage = author?.let { message("m", it, LocalDateTime(2026, 12, 20, 14, 5)) },
        unreadCount = 1,
    )

    @Test
    fun namesTheAuthorOnlyInGroups() {
        repository.conversations.value = listOf(
            summary("group", isGroup = true, OLENA),
            summary("direct", isGroup = false, OLENA),
            summary("mine", isGroup = true, ME),
            summary("empty", isGroup = true, author = null),
        )

        val chats = viewModel().state.value.chats

        assertEquals(listOf("Olena", null, null, null), chats.map { it.lastMessage?.authorName })
        assertEquals(listOf(null, null, MessageStatusUi.Read, null), chats.map { it.lastMessage?.myStatus })
        assertNull(chats.last().lastMessage)
        assertTrue(chats.first().lastMessage!!.day.isYesterday)
    }

    @Test
    fun showsWhoIsWritingInItsChat() {
        repository.conversations.value = listOf(summary("a", true, OLENA), summary("b", true, OLENA))
        val viewModel = viewModel()

        repository.typing.value = mapOf(ConversationId("b") to listOf("Taras"))

        assertEquals(listOf(emptyList(), listOf("Taras")), viewModel.state.value.chats.map { it.typing })
    }

    @Test
    fun theDemoSwitchTurnsTheConnectionOff() {
        val viewModel = viewModel()

        viewModel.onIntent(ChatsIntent.OnlineChanged(false))

        assertFalse(connection.isOnline.value)
        assertFalse(viewModel.state.value.isOnline)
    }

    @Test
    fun opensAChatAndTheContacts() {
        val viewModel = viewModel()

        viewModel.onIntent(ChatsIntent.ChatClicked("a"))
        assertEquals(ChatRoute.Conversation("a"), navigator.current)

        viewModel.onIntent(ChatsIntent.NewChatClicked)
        assertEquals(ChatRoute.NewChat, navigator.current)
    }
}
