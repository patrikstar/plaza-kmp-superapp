package io.github.patrikstar.plaza.feature.chat.presentation.conversation

import androidx.paging.testing.asSnapshot
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.chat.domain.MessageAuthor
import io.github.patrikstar.plaza.feature.chat.domain.MessageId
import io.github.patrikstar.plaza.feature.chat.domain.MessageStatus
import io.github.patrikstar.plaza.feature.chat.domain.Quote
import io.github.patrikstar.plaza.feature.chat.domain.Reaction
import io.github.patrikstar.plaza.feature.chat.presentation.MessageStatusUi
import io.github.patrikstar.plaza.feature.chat.presentation.navigation.ChatRoute
import io.github.patrikstar.plaza.feature.chat.presentation.testing.FakeChatRepository
import io.github.patrikstar.plaza.feature.chat.presentation.testing.FakeConnection
import io.github.patrikstar.plaza.feature.chat.presentation.testing.FakeMoneyFormatter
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

/** What a long press on a message leads to. */
@OptIn(ExperimentalCoroutinesApi::class)
class ConversationActionsTest : MainDispatcherTest() {

    private val repository = FakeChatRepository()

    // Lazy: the base class sets the main dispatcher only after this class is created.
    private val viewModel by lazy {
        ConversationViewModel(
            LVIV.id.value,
            repository,
            FakeConnection(),
            { TODAY },
            FakeMoneyFormatter,
            payFromChat = {},
            navigator = Navigator(ChatRoute.Conversation(LVIV.id.value)),
        )
    }
    private val state get() = viewModel.state.value

    private val mine = ConversationItem.Message(
        "mine", "Nine?", MessageStatusUi.Read, null, 9, 0, canReply = true, canReact = true, canChange = true,
    )
    private val theirs = ConversationItem.Message(
        id = "theirs",
        text = "Hi",
        myStatus = null,
        authorName = "Olena",
        hour = 9,
        minute = 0,
        reactions = listOf(ReactionUi("👍", 2, isMine = true), ReactionUi("😂", 1, isMine = false)),
        canReply = true,
        canReact = true,
    )

    @Test
    fun aMessageSaysWhatCanBeDoneWithIt() = runTest {
        val at = LocalDateTime(2026, 12, 21, 9, 0)
        repository.messages.value = listOf(
            message("deleted", ME, at, text = "").copy(isDeleted = true),
            message("failed", MessageAuthor.Me(MessageStatus.Failed), at),
            message("read", ME, at).copy(isEdited = true),
            message("theirs", OLENA, at).copy(
                quote = Quote(MessageId("read"), null, "text read", isDeleted = false),
                reactions = listOf(Reaction("👍", 1, isMine = true)),
            ),
        )

        val items = viewModel.messages.asSnapshot().filterIsInstance<ConversationItem.Message>().associateBy { it.id }

        assertFalse(items.getValue("deleted").hasMenu)
        assertEquals(
            Triple(false, false, true),
            items.getValue("failed").run { Triple(canReply, canReact, canChange) },
        )
        assertTrue(items.getValue("read").run { isEdited && canReply && canReact && canChange })
        val fromOlena = items.getValue("theirs")
        assertFalse(fromOlena.canChange)
        assertEquals(QuoteUi(null, "text read", isDeleted = false), fromOlena.quote)
        assertEquals(listOf(ReactionUi("👍", 1, isMine = true)), fromOlena.reactions)
    }

    @Test
    fun theMenuMarksMyReaction() {
        viewModel.onIntent(ConversationIntent.MessageMenuOpened(theirs))

        assertEquals(theirs, state.menu?.message)
        assertEquals(Reaction.Choices, state.menu?.reactions?.map { it.emoji })
        assertEquals(listOf("👍"), state.menu?.reactions?.filter { it.isMine }?.map { it.emoji })
    }

    @Test
    fun aDeletedMessageHasNoMenu() {
        viewModel.onIntent(
            ConversationIntent.MessageMenuOpened(theirs.copy(canReply = false, canReact = false, isDeleted = true)),
        )

        assertNull(state.menu)
    }

    @Test
    fun theSameReactionIsTakenBackAndAnotherReplacesIt() {
        viewModel.onIntent(ConversationIntent.MessageMenuOpened(theirs))
        viewModel.onIntent(ConversationIntent.ReactionClicked(theirs, "👍"))
        viewModel.onIntent(ConversationIntent.ReactionClicked(theirs, "😂"))

        assertNull(state.menu)
        assertEquals(listOf("theirs" to null, "theirs" to "😂"), repository.reacted)
    }

    @Test
    fun aReplyKeepsWhatWasBeingWritten() {
        viewModel.onIntent(ConversationIntent.InputChanged("Sure"))
        viewModel.onIntent(ConversationIntent.ReplyClicked(theirs))
        assertEquals(Draft.Reply("theirs", "Olena", "Hi"), state.draft)

        viewModel.onIntent(ConversationIntent.SendClicked)

        assertEquals(listOf("Sure"), repository.sent)
        assertEquals("theirs", repository.repliedTo)
        assertNull(state.draft)
        assertEquals("", state.input)
    }

    @Test
    fun savingAChangeBringsBackWhatWasBeingWritten() {
        viewModel.onIntent(ConversationIntent.InputChanged("Unfinished"))
        viewModel.onIntent(ConversationIntent.EditClicked(mine))
        assertEquals("Nine?", state.input)

        viewModel.onIntent(ConversationIntent.InputChanged("Ten?"))
        viewModel.onIntent(ConversationIntent.SendClicked)

        assertEquals(listOf("mine" to "Ten?"), repository.edited)
        assertTrue(repository.sent.isEmpty())
        assertNull(state.draft)
        assertEquals("Unfinished", state.input)
    }

    @Test
    fun aDroppedChangeAlsoBringsItBack() {
        viewModel.onIntent(ConversationIntent.InputChanged("Unfinished"))
        viewModel.onIntent(ConversationIntent.EditClicked(mine))
        viewModel.onIntent(ConversationIntent.EditClicked(mine.copy(id = "other", text = "Other")))
        viewModel.onIntent(ConversationIntent.DraftCancelled)

        assertEquals("Unfinished", state.input)
        assertNull(state.draft)
        assertTrue(repository.edited.isEmpty())
    }

    @Test
    fun aFailedChangeCanBeSavedAgain() {
        viewModel.onIntent(ConversationIntent.EditClicked(mine))
        viewModel.onIntent(ConversationIntent.InputChanged("Ten?"))
        repository.failure = AppError("boom")

        viewModel.onIntent(ConversationIntent.SendClicked)

        assertEquals("Ten?", state.input)
        assertEquals("mine", assertIs<Draft.Edit>(state.draft).messageId)
    }

    @Test
    fun deletingAsksFirst() {
        viewModel.onIntent(ConversationIntent.EditClicked(mine))
        viewModel.onIntent(ConversationIntent.DeleteClicked("mine"))
        assertEquals(ConversationDialog.ConfirmDelete("mine"), viewModel.overlays.value.dialog)
        assertTrue(repository.deleted.isEmpty())

        viewModel.onIntent(ConversationIntent.DeleteConfirmed("mine"))

        assertNull(viewModel.overlays.value.dialog)
        assertEquals(listOf("mine"), repository.deleted)
        assertNull(state.draft)
        assertEquals("", state.input)
    }
}
