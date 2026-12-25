package io.github.patrikstar.plaza.feature.chat.presentation.conversation

import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.testing.asSnapshot
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.ScreenDialogAction
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.chat.api.ChatRoute
import io.github.patrikstar.plaza.feature.chat.domain.Message
import io.github.patrikstar.plaza.feature.chat.domain.MessageAuthor
import io.github.patrikstar.plaza.feature.chat.domain.MessageStatus
import io.github.patrikstar.plaza.feature.chat.domain.MessageText
import io.github.patrikstar.plaza.feature.chat.presentation.MessageStatusUi
import io.github.patrikstar.plaza.feature.chat.presentation.testing.FakeChatRepository
import io.github.patrikstar.plaza.feature.chat.presentation.testing.FakeMoneyFormatter
import io.github.patrikstar.plaza.feature.chat.presentation.testing.FakeTransferCards
import io.github.patrikstar.plaza.feature.chat.presentation.testing.LVIV
import io.github.patrikstar.plaza.feature.chat.presentation.testing.ME
import io.github.patrikstar.plaza.feature.chat.presentation.testing.OLENA
import io.github.patrikstar.plaza.feature.chat.presentation.testing.TODAY
import io.github.patrikstar.plaza.feature.chat.presentation.testing.message
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class ConversationViewModelTest : MainDispatcherTest() {

    private val repository = FakeChatRepository()
    private val navigator =
        Navigator(ChatRoute.Chats).apply { navigate(ChatRoute.Conversation(LVIV.id.value)) }

    private fun viewModel(id: String = LVIV.id.value, firstText: String = "") = ConversationViewModel(
        ChatRoute.Conversation(id, firstText),
        repository,
        FakeTransferCards(),
        { TODAY },
        FakeMoneyFormatter,
        navigator,
    )

    @Test
    fun aTextToStartFromIsNotSentByItself() {
        val viewModel = viewModel(firstText = "Is it still for sale?")

        assertEquals("Is it still for sale?", viewModel.state.value.input)
        assertEquals(emptyList(), repository.sent)

        viewModel.onIntent(ConversationIntent.SendClicked)
        assertEquals(listOf("Is it still for sale?"), repository.sent)
        assertEquals("", viewModel.state.value.input)
    }

    @Test
    fun showsWhoIsInTheGroupAndWhoIsWriting() {
        val viewModel = viewModel()
        repository.typing.value = mapOf(LVIV.id to listOf("Olena"))
        repository.isOnline.value = false

        val state = viewModel.state.value
        assertEquals("Weekend in Lviv", state.title)
        assertEquals(listOf("Olena", "Taras"), state.participants)
        assertEquals(listOf("Olena"), state.typing)
        assertFalse(state.isOnline)
    }

    @Test
    fun anUnknownConversationShowsNotFound() {
        assertEquals(ScreenDialog.NotFound, viewModel("gone").overlays.value.dialog)
    }

    @Test
    fun messagesThatCantBeWatchedAskToTryAgain() = runTest {
        repository.changesFailure = IllegalStateException("database")
        val viewModel = viewModel()
        val dialog = assertIs<ScreenDialog.LoadFailed>(viewModel.overlays.value.dialog)

        repository.changesFailure = null
        viewModel.onDialogAction(dialog, ScreenDialogAction.Retry)

        assertNull(viewModel.overlays.value.dialog)
    }

    @Test
    fun unreadMessagesThatCantBeCountedAreMarkedReadAfterRetry() = runTest {
        repository.unreadFailure = IllegalStateException("database")
        val viewModel = viewModel()
        viewModel.onIntent(ConversationIntent.VisibilityChanged(isVisible = true))
        val dialog = assertIs<ScreenDialog.LoadFailed>(viewModel.overlays.value.dialog)

        repository.unreadFailure = null
        repository.unread.value = 2
        viewModel.onDialogAction(dialog, ScreenDialogAction.Retry)

        assertNull(viewModel.overlays.value.dialog)
        assertEquals(1, repository.markReadCalls)
    }

    @Test
    fun aDaysHeaderComesAfterItsOldestMessage() = runTest {
        repository.messages.value = listOf(
            message("4", ME, LocalDateTime(2026, 12, 21, 9, 5)),
            message("3", OLENA, LocalDateTime(2026, 12, 20, 18, 0)),
            message("2", OLENA, LocalDateTime(2026, 12, 20, 17, 0)),
            message("1", MessageAuthor.Me(MessageStatus.Failed), LocalDateTime(2026, 12, 1, 8, 0)),
        )

        val items = viewModel().messages.asSnapshot()

        assertEquals(
            listOf("4", "day-2026-12-21", "3", "2", "day-2026-12-20", "1", "day-2026-12-1"),
            items.map { it.key },
        )
        assertTrue(assertIs<ConversationItem.DayHeader>(items[1]).day.isToday)
        assertTrue(assertIs<ConversationItem.DayHeader>(items[4]).day.isYesterday)
        val mine = assertIs<ConversationItem.Message>(items[0])
        assertEquals(MessageStatusUi.Read, mine.myStatus)
        assertNull(mine.authorName)
        assertEquals(9 to 5, mine.hour to mine.minute)
        val theirs = assertIs<ConversationItem.Message>(items[2])
        assertEquals("Olena", theirs.authorName)
        assertFalse(theirs.isMine)
    }

    @Test
    fun aReloadBringsBackAsManyMessagesAsWereLoaded() = runTest {
        repository.messages.value = (200 downTo 1).map { message("$it", ME, LocalDateTime(2026, 12, 21, 9, 0)) }
        val source = MessagesPagingSource(repository, LVIV.id)
        val first = assertIs<PagingSource.LoadResult.Page<MessagesKey, *>>(source.refresh(key = null))
        val second = assertIs<PagingSource.LoadResult.Page<MessagesKey, *>>(source.refresh(key = first.nextKey))

        @Suppress("UNCHECKED_CAST") // Both pages are of messages; assertIs can't say so.
        val loaded = listOf(first, second) as List<PagingSource.LoadResult.Page<MessagesKey, Message>>

        val key = source.getRefreshKey(PagingState(loaded, null, PagingConfig(PAGE), 0))
        val reloaded = assertIs<PagingSource.LoadResult.Page<MessagesKey, *>>(source.refresh(key))

        assertEquals(2 * PAGE, reloaded.data.size)
        assertEquals(loaded.flatMap { it.data }, reloaded.data)
    }

    private suspend fun MessagesPagingSource.refresh(key: MessagesKey?) =
        load(PagingSource.LoadParams.Refresh(key, loadSize = PAGE, placeholdersEnabled = false))

    @Test
    fun sendingEmptiesTheField() {
        val viewModel = viewModel()
        viewModel.onIntent(ConversationIntent.InputChanged("Hi all"))

        viewModel.onIntent(ConversationIntent.SendClicked)
        viewModel.onIntent(ConversationIntent.SendClicked)

        assertEquals(listOf("Hi all"), repository.sent)
        assertEquals("", viewModel.state.value.input)
    }

    @Test
    fun blankTextIsNotSent() {
        val viewModel = viewModel()
        viewModel.onIntent(ConversationIntent.InputChanged("  \n"))

        assertFalse(viewModel.state.value.canSend)
        viewModel.onIntent(ConversationIntent.SendClicked)

        assertTrue(repository.sent.isEmpty())
    }

    @Test
    fun aFailureToQueuePutsTheTextBack() {
        repository.failure = AppError("boom")
        val viewModel = viewModel()
        viewModel.onIntent(ConversationIntent.InputChanged("Hi all"))

        viewModel.onIntent(ConversationIntent.SendClicked)

        assertEquals("Hi all", viewModel.state.value.input)
        assertEquals(ScreenDialog.GeneralError, viewModel.overlays.value.dialog)
    }

    @Test
    fun theFieldStopsAtTheLongestMessage() {
        val viewModel = viewModel()

        viewModel.onIntent(ConversationIntent.InputChanged("a".repeat(MessageText.MAX_LENGTH + 10)))

        assertEquals(MessageText.MAX_LENGTH, viewModel.state.value.input.length)
    }

    @Test
    fun writingIsReportedButNotEmptyingTheField() {
        val viewModel = viewModel()

        listOf("H", "Hi", "Hi", "").forEach { viewModel.onIntent(ConversationIntent.InputChanged(it)) }

        assertEquals(2, repository.typingReports)
    }

    @Test
    fun retrySendsThatMessageAgain() {
        viewModel().onIntent(ConversationIntent.RetryClicked("7"))

        assertEquals(listOf("7"), repository.retried)
    }

    @Test
    fun onlySeenMessagesAreRead() {
        repository.unread.value = 2
        val viewModel = viewModel()
        assertEquals(0, repository.markReadCalls)

        viewModel.onIntent(ConversationIntent.VisibilityChanged(true))
        assertEquals(1, repository.markReadCalls)

        repository.unread.value = 1
        assertEquals(2, repository.markReadCalls)

        viewModel.onIntent(ConversationIntent.VisibilityChanged(false))
        repository.unread.value = 1
        assertEquals(2, repository.markReadCalls)
    }

    private companion object {
        const val PAGE = 30
    }
}
