package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.chat.domain.ConversationId
import io.github.patrikstar.plaza.feature.chat.domain.MessageStatus
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest

class OutboxSenderTest {

    private val chat = ChatFixture()
    private val offline = Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION))

    @AfterTest
    fun close() = chat.database.close()

    private suspend fun chatWithDanylo(): ConversationId {
        chat.repository.observeConversations().first()
        return chat.openDirectChat()
    }

    private suspend fun statuses(id: ConversationId, count: Int) = chat.messages(id).take(count).map { it.status }

    @Test
    fun sendsInTheOrderWritten() = runTest {
        val id = chatWithDanylo()
        chat.repository.sendMessage(id, "one")
        chat.repository.sendMessage(id, "two")

        assertTrue(chat.outbox.sendQueued())

        assertEquals(listOf("one", "two"), chat.remote.sent.map { it.text })
        assertEquals(listOf(MessageStatus.Sent, MessageStatus.Sent), statuses(id, 2))
        assertEquals(0, chat.dao.observeOutboxSize().first())
    }

    @Test
    fun offlineMessagesWaitAndKeepTheirOrder() = runTest {
        val id = chatWithDanylo()
        chat.remote.answer = { offline }
        chat.repository.sendMessage(id, "one")
        chat.repository.sendMessage(id, "two")

        assertFalse(chat.outbox.sendQueued())

        assertEquals(listOf("one"), chat.remote.sent.map { it.text })
        assertEquals(listOf(MessageStatus.Sending, MessageStatus.Sending), statuses(id, 2))
    }

    @Test
    fun givesUpOnlyOnMessagesThatWaitedLongEnough() = runTest {
        val id = chatWithDanylo()
        chat.remote.answer = { offline }
        chat.repository.sendMessage(id, "old")
        chat.clock += OutboxSender.GIVE_UP_AFTER
        chat.repository.sendMessage(id, "new")

        chat.outbox.sendQueued()

        assertEquals(listOf(MessageStatus.Sending, MessageStatus.Failed), statuses(id, 2))
        assertEquals("new", chat.dao.nextOutgoing()?.message?.text)
    }

    @Test
    fun aMessageLeftFromYesterdayIsTriedBeforeGivingUp() = runTest {
        val id = chatWithDanylo()
        chat.repository.sendMessage(id, "yesterday")
        chat.clock += 1.days

        chat.outbox.sendQueued()

        assertEquals(listOf(MessageStatus.Sent), statuses(id, 1))
    }

    @Test
    fun aRefusedMessageFailsAtOnceAndDoesNotBlockTheNext() = runTest {
        val id = chatWithDanylo()
        chat.remote.answer = {
            if ((it as OutgoingAction.Message).text ==
                "bad"
            ) {
                Outcome.Failure(AppError("chat.refused"))
            } else {
                Outcome.Success(Unit)
            }
        }
        chat.repository.sendMessage(id, "bad")
        chat.repository.sendMessage(id, "good")

        assertTrue(chat.outbox.sendQueued())

        assertEquals(listOf(MessageStatus.Sent, MessageStatus.Failed), statuses(id, 2))
    }

    @Test
    fun readBeforeTheAnswerToTheSendStaysRead() = runTest {
        val id = chatWithDanylo()
        chat.repository.sendMessage(id, "hi")
        val message = chat.dao.nextOutgoing()!!.message
        chat.receiver.receive(ChatEvent.MessagesRead(id.value, message.id))

        chat.outbox.sendQueued()

        assertEquals(listOf(MessageStatus.Read), statuses(id, 1))
    }

    @Test
    fun aFailedMessageIsNotMarkedRead() = runTest {
        val id = chatWithDanylo()
        chat.remote.answer =
            {
                if ((it as OutgoingAction.Message).text ==
                    "bad"
                ) {
                    Outcome.Failure(AppError("no"))
                } else {
                    Outcome.Success(Unit)
                }
            }
        chat.repository.sendMessage(id, "bad")
        chat.repository.sendMessage(id, "good")
        chat.outbox.sendQueued()
        val good = chat.messages(id).first()

        chat.receiver.receive(ChatEvent.MessagesRead(id.value, good.id.value))

        assertEquals(listOf(MessageStatus.Read, MessageStatus.Failed), statuses(id, 2))
    }

    @Test
    fun sendsAsSoonAsTheConnectionIsBack() = runTest {
        val id = chatWithDanylo()
        chat.remote.isConnected.value = false
        chat.remote.answer = { if (chat.remote.isConnected.value) Outcome.Success(Unit) else offline }
        chat.repository.sendMessage(id, "hi")
        val running = launch { chat.outbox.run() }

        chat.remote.isConnected.first { !it }
        chat.remote.isConnected.value = true

        chat.dao.observeOutboxSize().first { it == 0 }
        assertEquals(listOf(MessageStatus.Sent), statuses(id, 1))
        running.cancel()
    }

    @Test
    fun aRetryLimitLeavesRoomForSeveralTries() {
        assertTrue(OutboxSender.GIVE_UP_AFTER > OutboxSender.RETRY_DELAY * 3)
        assertTrue(OutboxSender.GIVE_UP_AFTER < 60.seconds)
    }
}
