package io.github.patrikstar.plaza.feature.chat.data

import app.cash.turbine.test
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.chat.data.FakeChatServer.Companion.DANYLO
import io.github.patrikstar.plaza.feature.chat.domain.ConversationId
import io.github.patrikstar.plaza.feature.chat.domain.Message
import io.github.patrikstar.plaza.feature.chat.domain.MessageId
import io.github.patrikstar.plaza.feature.chat.domain.MessageStatus
import io.github.patrikstar.plaza.feature.chat.domain.Reaction
import io.github.patrikstar.plaza.feature.transfers.api.TransferId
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
    private lateinit var id: ConversationId

    @AfterTest
    fun close() = chat.database.close()

    private suspend fun openChat() {
        id = chat.addPerson()
    }

    private suspend fun send(text: String): Message {
        repository.sendMessage(id, text)
        return newest()
    }

    private suspend fun newest() = chat.messages(id).first()

    private suspend fun receive(messageId: String, text: String) = chat.receive(id, messageId, text)

    private suspend fun danyloReacts(messageId: String, emoji: String) {
        chat.server.react(id.value, DANYLO.id, messageId, emoji)
        chat.syncAll()
    }

    @Test
    fun aReplyShowsTheQuotedMessageAsItIsNow() = runTest {
        openChat()
        receive("theirs", "Shall we play?")

        repository.sendMessage(id, "Yes", replyTo = MessageId("theirs"))
        chat.outbox.sendQueued()

        val quote = newest().quote!!
        assertEquals("Danylo Koval" to "Shall we play?", quote.authorName to quote.text)
        assertEquals("theirs", chat.server.sent.single().replyToId)

        val mine = newest()
        chat.receive(id, "answer", "Good", replyToId = mine.id.value)
        repository.deleteMessage(mine.id)

        val quoteOfMine = newest().quote!!
        assertNull(quoteOfMine.authorName)
        assertEquals("" to true, quoteOfMine.text to quoteOfMine.isDeleted)
    }

    @Test
    fun aMessageAboutMoneyHasOnlyItsTransferAndCantBeChanged() = runTest {
        openChat()
        chat.server.putTransfer(id.value, FakeChatServer.ME, "money", transferId = "t1")
        chat.syncAll()

        val message = newest()
        assertEquals(TransferId("t1") to "", message.transferId to message.text)
        assertFalse(message.canChange)
        assertIs<Outcome.Failure>(repository.deleteMessage(message.id))

        repository.sendMessage(id, "That was me", replyTo = message.id)
        assertEquals(TransferId("t1"), newest().quote!!.transferId)
    }

    @Test
    fun anEditIsSentAfterTheMessage() = runTest {
        openChat()
        val message = send("Helo")
        repository.editMessage(message.id, " Hello ")

        chat.outbox.sendQueued()

        assertEquals("Hello" to true, newest().let { it.text to it.isEdited })
        assertEquals(OutgoingAction.Edit(id.value, message.id.value, "Hello"), chat.server.actions.last())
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
        chat.server.errorFor = { AppError("chat.refused") }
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
        danyloReacts(message.id.value, "👍")

        repository.deleteMessage(message.id)
        chat.outbox.sendQueued()
        danyloReacts(message.id.value, "❤️")

        val deleted = newest()
        assertEquals(message.id, deleted.id)
        assertTrue(deleted.isDeleted && deleted.text.isEmpty() && deleted.reactions.isEmpty())
        assertFalse(deleted.canChange || deleted.canReply || deleted.canReact)
        assertEquals(OutgoingAction.Delete(id.value, message.id.value), chat.server.actions.last())
    }

    @Test
    fun aMessageDeletedBeforeItWasSentNeverGoesOut() = runTest {
        openChat()
        chat.server.errorFor = { offline }
        val message = send("Secret")
        chat.outbox.sendQueued()
        repository.editMessage(message.id, "Still secret")
        repository.deleteMessage(message.id)
        chat.server.actions.clear()
        chat.server.errorFor = { null }

        assertTrue(chat.outbox.sendQueued())

        assertEquals(listOf<OutgoingAction>(OutgoingAction.Delete(id.value, message.id.value)), chat.server.actions)
    }

    @Test
    fun aRefusedMessageTakesItsEditsAlongButNotOtherActions() = runTest {
        openChat()
        receive("theirs", "Hi")
        chat.server.errorFor = { offline }
        val message = send("Helo")
        chat.outbox.sendQueued()
        repository.editMessage(message.id, "Hello")
        repository.react(MessageId("theirs"), "👍")
        chat.server.errorFor = { if (it is OutgoingAction.Message) AppError("chat.refused") else offline }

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
        danyloReacts("theirs", "❤️")
        chat.outbox.sendQueued()

        assertEquals(listOf(Reaction("❤️", count = 2, isMine = true)), newest().reactions)
        assertEquals(OutgoingAction.React(id.value, "theirs", "❤️"), chat.server.actions.last())

        repository.react(theirs, null)
        chat.outbox.sendQueued()

        assertEquals(listOf(Reaction("❤️", count = 1, isMine = false)), newest().reactions)
        assertEquals(OutgoingAction.React(id.value, "theirs", null), chat.server.actions.last())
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
