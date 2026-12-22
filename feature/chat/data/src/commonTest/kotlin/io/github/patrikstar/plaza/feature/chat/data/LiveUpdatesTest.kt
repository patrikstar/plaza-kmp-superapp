package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.feature.chat.contract.LiveSignal
import io.github.patrikstar.plaza.feature.chat.data.FakeChatServer.Companion.DANYLO
import io.github.patrikstar.plaza.feature.chat.data.FakeChatServer.Companion.ME
import io.github.patrikstar.plaza.feature.chat.domain.ConversationId
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

class LiveUpdatesTest {

    private val chat = ChatFixture()
    private val server = chat.server
    private val repository = chat.repository
    private val typing = chat.typing.byConversation

    @AfterTest
    fun close() = chat.database.close()

    /** With Danylo as a contact and the connection open. */
    private fun live(test: suspend TestScope.(ConversationId) -> Unit) = runTest {
        val id = chat.addPerson()
        val running = launch { chat.live.run(ME) }
        server.openedConnections.first { it == 1 }
        server.connection.send(LiveSignal.Connected)
        test(id)
        running.cancel()
    }

    private suspend fun awaitText(text: String) =
        repository.observeConversations().first { chats -> chats.any { it.lastMessage?.text == text } }

    @Test
    fun aSignalBringsTheMessage() = live { id ->
        val message = server.put(id.value, DANYLO.id, "1", "Hi")!!
        server.connection.send(LiveSignal.Changed(id.value, message.version))

        awaitText("Hi")
    }

    @Test
    fun whatWasMissedComesWithTheNextConnection() = live { id ->
        for (reason in listOf(IOException("gone"), CancellationException("the socket is closed"), null)) {
            val lost = server.connection
            server.connection = Channel(Channel.UNLIMITED)
            lost.close(reason)
            chat.live.isConnected.first { !it }

            server.put(id.value, DANYLO.id, "m-$reason", "after $reason")
            server.connection.send(LiveSignal.Connected)

            awaitText("after $reason")
            chat.live.isConnected.first { it }
        }
    }

    @Test
    fun typingIsShownUntilItIsNotRepeated() = live { id ->
        server.connection.send(LiveSignal.Typing(id.value))
        assertEquals(mapOf(id.value to setOf(DANYLO.id)), typing.first { it.isNotEmpty() })

        typing.first { it.isEmpty() }
    }

    @Test
    fun aMessageEndsTyping() = live { id ->
        chat.typing.set(id.value, DANYLO.id, isTyping = true)

        chat.receive(id, "1", "Hi")

        assertTrue(typing.value.isEmpty())
    }

    @Test
    fun myTypingIsReportedOnceInAWhile() = live { id ->
        delay(100.milliseconds)
        repeat(10) {
            repository.reportTyping(id)
            delay(100.milliseconds)
        }
        assertEquals(listOf<LiveSignal>(LiveSignal.Typing(id.value)), server.heard)

        delay(LiveUpdates.TYPING_REPORT_INTERVAL)
        assertEquals(1, server.heard.size)
        repository.reportTyping(id)
        delay(100.milliseconds)
        assertEquals(2, server.heard.size)
    }
}
