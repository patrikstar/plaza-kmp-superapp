package io.github.patrikstar.plaza.feature.chat.data

import app.cash.turbine.test
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.chat.domain.ConversationId
import io.github.patrikstar.plaza.feature.chat.domain.Message
import io.github.patrikstar.plaza.feature.chat.domain.MessageId
import io.github.patrikstar.plaza.feature.chat.domain.MessageStatus
import io.github.patrikstar.plaza.feature.chat.domain.Reaction
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class MessageActionsTest {

    private val chat = ChatFixture()
    private val repository = chat.repository
    private val offline = Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION))
    private lateinit var id: ConversationId

    @AfterTest
    fun close() = chat.database.close()

    private suspend fun openChat() {
        repository.observeConversations().first()
        id = chat.openDirectChat()
    }

    private suspend fun send(text: String): Message {
        repository.sendMessage(id, text)
        return newest()
    }

    private suspend fun newest() = chat.messages(id).first()

    private suspend fun receive(messageId: String, text: String) =
        chat.receiver.receive(ChatEvent.MessageReceived(id.value, messageId, "demo-danylo", text))

    @Test
    fun aReplyShowsTheQuotedMessageAsItIsNow() = runTest {
        openChat()
        receive("theirs", "Shall we play?")

        repository.sendMessage(id, "Yes", replyTo = MessageId("theirs"))
        chat.outbox.sendQueued()

        val quote = newest().quote!!
        assertEquals("Danylo Koval" to "Shall we play?", quote.authorName to quote.text)
        assertEquals("theirs", chat.remote.sent.single().replyToId)

        val mine = newest()
        chat.receiver.receive(ChatEvent.MessageReceived(id.value, "answer", "demo-danylo", "Good", mine.id.value))
        repository.deleteMessage(mine.id)

        val quoteOfMine = newest().quote!!
        assertNull(quoteOfMine.authorName)
        assertEquals("" to true, quoteOfMine.text to quoteOfMine.isDeleted)
    }

    @Test
    fun anEditIsSentAfterTheMessage() = runTest {
        openChat()
        val message = send("Helo")
        repository.editMessage(message.id, " Hello ")

        chat.outbox.sendQueued()

        assertEquals("Hello" to true, newest().let { it.text to it.isEdited })
        assertEquals(OutgoingAction.Edit(id.value, message.id.value, "Hello"), chat.remote.actions.last())
    }

    @Test
    fun theSameTextIsNotAnEdit() = runTest {
        openChat()
        val message = send("Hello")
        chat.outbox.sendQueued()

        repository.editMessage(message.id, "Hello ")

        assertFalse(newest().isEdited)
        assertEquals(0, chat.dao.observeOutboxSize().first())
    }

    @Test
    fun aFailedMessageIsEditedAndDeletedOnlyHere() = runTest {
        openChat()
        chat.remote.answer = { Outcome.Failure(AppError("chat.refused")) }
        val message = send("Helo")
        chat.outbox.sendQueued()

        repository.editMessage(message.id, "Hello")

        assertEquals("Hello" to false, newest().let { it.text to it.isEdited })
        assertEquals(0, chat.dao.observeOutboxSize().first())

        repository.deleteMessage(message.id)
        assertTrue(chat.messages(id).none { it.id == message.id })
    }

    @Test
    fun aDeletedMessageKeepsItsPlaceWithoutTextAndReactions() = runTest {
        openChat()
        val message = send("Secret")
        chat.outbox.sendQueued()
        chat.receiver.receive(ChatEvent.ReactionChanged(id.value, message.id.value, "demo-danylo", "👍"))

        repository.deleteMessage(message.id)
        chat.outbox.sendQueued()
        chat.receiver.receive(ChatEvent.ReactionChanged(id.value, message.id.value, "demo-danylo", "❤️"))

        val deleted = newest()
        assertEquals(message.id, deleted.id)
        assertTrue(deleted.isDeleted && deleted.text.isEmpty() && deleted.reactions.isEmpty())
        assertFalse(deleted.canChange || deleted.canReply || deleted.canReact)
        assertEquals(OutgoingAction.Delete(id.value, message.id.value), chat.remote.actions.last())
    }

    @Test
    fun aMessageDeletedBeforeItWasSentNeverGoesOut() = runTest {
        openChat()
        chat.remote.answer = { offline }
        val message = send("Secret")
        chat.outbox.sendQueued()
        repository.editMessage(message.id, "Still secret")
        repository.deleteMessage(message.id)
        chat.remote.actions.clear()
        chat.clock += OutboxSender.GIVE_UP_AFTER
        chat.remote.answer = { Outcome.Success(Unit) }

        assertTrue(chat.outbox.sendQueued())

        assertEquals(listOf<OutgoingAction>(OutgoingAction.Delete(id.value, message.id.value)), chat.remote.actions)
    }

    @Test
    fun givingUpOnAMessageDropsItsEditsButKeepsOtherActions() = runTest {
        openChat()
        receive("theirs", "Hi")
        chat.remote.answer = { offline }
        val message = send("Helo")
        repository.editMessage(message.id, "Hello")
        repository.react(MessageId("theirs"), "👍")
        chat.clock += OutboxSender.GIVE_UP_AFTER

        chat.outbox.sendQueued()

        assertEquals(MessageStatus.Failed, chat.messages(id).first { it.id == message.id }.status)
        assertEquals(1, chat.dao.observeOutboxSize().first())
        assertEquals("theirs", chat.dao.nextOutgoing()?.message?.id)
    }

    @Test
    fun aPersonHasOneReactionAndCanTakeItBack() = runTest {
        openChat()
        receive("theirs", "Hi")
        val theirs = MessageId("theirs")
        repository.react(theirs, "👍")
        repository.react(theirs, "❤️")
        chat.receiver.receive(ChatEvent.ReactionChanged(id.value, "theirs", "demo-danylo", "❤️"))
        chat.outbox.sendQueued()

        assertEquals(listOf(Reaction("❤️", count = 2, isMine = true)), newest().reactions)
        assertEquals(OutgoingAction.React(id.value, "theirs", "❤️"), chat.remote.actions.last())

        repository.react(theirs, null)
        chat.outbox.sendQueued()

        assertEquals(listOf(Reaction("❤️", count = 1, isMine = false)), newest().reactions)
        assertEquals(OutgoingAction.React(id.value, "theirs", null), chat.remote.actions.last())
    }

    @Test
    fun aReactionReloadsTheMessages() = runTest {
        openChat()
        receive("theirs", "Hi")
        repository.observeMessageChanges().test {
            awaitItem()
            repository.react(MessageId("theirs"), "👍")
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun someoneElsesMessageCantBeChanged() = runTest {
        openChat()
        receive("theirs", "Hi")

        assertIs<Outcome.Failure>(repository.editMessage(MessageId("theirs"), "Bye"))
        assertIs<Outcome.Failure>(repository.deleteMessage(MessageId("theirs")))
        assertFalse(newest().canChange)
    }
}
