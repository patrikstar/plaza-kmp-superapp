package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.feature.chat.domain.ConversationId
import io.github.patrikstar.plaza.feature.chat.domain.MessageStatus
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest

class OutboxSenderTest {

    private val chat = ChatFixture()

    @AfterTest
    fun close() = chat.database.close()

    private suspend fun statuses(id: ConversationId, count: Int) = chat.messages(id).take(count).map { it.status }

    @Test
    fun sendsInTheOrderWritten() = runTest {
        val id = chat.addPerson()
        chat.repository.sendMessage(id, "one")
        chat.repository.sendMessage(id, "two")

        assertTrue(chat.outbox.sendQueued())

        assertEquals(listOf("one", "two"), chat.server.sent.map { it.text })
        assertEquals(listOf(MessageStatus.Sent, MessageStatus.Sent), statuses(id, 2))
        assertEquals(0, chat.dao.observeOutboxSize().first())
    }

    @Test
    fun offlineMessagesWaitAndKeepTheirOrder() = runTest {
        val id = chat.addPerson()
        chat.server.errorFor = { offline }
        chat.repository.sendMessage(id, "one")
        chat.repository.sendMessage(id, "two")

        assertFalse(chat.outbox.sendQueued())

        assertEquals(listOf("one"), chat.server.sent.map { it.text })
        assertEquals(listOf(MessageStatus.Sending, MessageStatus.Sending), statuses(id, 2))
    }

    @Test
    fun aMessageWaitsForTheConnectionAsLongAsItTakes() = runTest {
        val id = chat.addPerson()
        chat.server.errorFor = { offline }
        chat.repository.sendMessage(id, "yesterday")
        chat.outbox.sendQueued()
        chat.clock += 1.days

        chat.outbox.sendQueued()
        assertEquals(listOf(MessageStatus.Sending), statuses(id, 1))

        chat.server.errorFor = { null }
        chat.outbox.sendQueued()
        assertEquals(listOf(MessageStatus.Sent), statuses(id, 1))
    }

    @Test
    fun aRefusedMessageFailsAtOnceAndDoesNotBlockTheNext() = runTest {
        val id = chat.addPerson()
        chat.server.errorFor = { refusedIfBad(it) }
        chat.repository.sendMessage(id, "bad")
        chat.repository.sendMessage(id, "good")

        assertTrue(chat.outbox.sendQueued())

        assertEquals(listOf(MessageStatus.Sent, MessageStatus.Failed), statuses(id, 2))
    }

    @Test
    fun readBeforeTheAnswerToTheSendStaysRead() = runTest {
        val id = chat.addPerson()
        chat.repository.sendMessage(id, "hi")
        val message = chat.dao.nextOutgoing()!!.message
        chat.server.put(id.value, FakeChatServer.ME, message.id, message.text)
        chat.server.readByThem(id.value)
        chat.syncAll()

        chat.outbox.sendQueued()

        assertEquals(listOf(MessageStatus.Read), statuses(id, 1))
    }

    @Test
    fun aFailedMessageIsNotMarkedRead() = runTest {
        val id = chat.addPerson()
        chat.server.errorFor = { refusedIfBad(it) }
        chat.repository.sendMessage(id, "bad")
        chat.repository.sendMessage(id, "good")
        chat.outbox.sendQueued()

        chat.server.readByThem(id.value)
        chat.syncAll()

        assertEquals(listOf(MessageStatus.Read, MessageStatus.Failed), statuses(id, 2))
    }

    @Test
    fun sendsAsSoonAsTheConnectionIsBack() = runTest {
        val id = chat.addPerson()
        chat.isConnected.value = false
        chat.server.errorFor = { if (chat.isConnected.value) null else offline }
        chat.repository.sendMessage(id, "hi")
        val running = launch { chat.outbox.run() }

        chat.isConnected.first { !it }
        chat.isConnected.value = true

        chat.dao.observeOutboxSize().first { it == 0 }
        assertEquals(listOf(MessageStatus.Sent), statuses(id, 1))
        running.cancel()
    }

    @Test
    fun messagesWaitForTheNextSignInWhenTheSessionIsOver() = runTest {
        val id = chat.addPerson()
        chat.repository.sendMessage(id, "hi")
        chat.server.errorFor = {
            chat.currentUser.id.value = null
            AppError("auth.token.invalid")
        }

        assertFalse(chat.outbox.sendQueued())
        assertEquals(listOf(MessageStatus.Sending), statuses(id, 1))
    }

    private fun refusedIfBad(action: OutgoingAction): AppError? =
        AppError("chat.refused").takeIf { (action as? OutgoingAction.Message)?.text == "bad" }
}
