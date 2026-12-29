package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.chat.data.FakeChatServer.Companion.DANYLO
import io.github.patrikstar.plaza.feature.chat.data.FakeChatServer.Companion.MARTA
import io.github.patrikstar.plaza.feature.chat.data.FakeChatServer.Companion.ME
import io.github.patrikstar.plaza.feature.chat.domain.ContactId
import io.github.patrikstar.plaza.feature.chat.domain.ConversationId
import io.github.patrikstar.plaza.feature.chat.domain.MessageAuthor
import io.github.patrikstar.plaza.feature.chat.domain.MessageId
import io.github.patrikstar.plaza.feature.chat.domain.MessageStatus
import io.github.patrikstar.plaza.feature.chat.domain.Reaction
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class ChatSyncTest {

    private val chat = ChatFixture()
    private val server = chat.server
    private val repository = chat.repository

    @AfterTest
    fun close() = chat.database.close()

    @Test
    fun afterASignInEverythingComesBack() = runTest {
        val id = server.addConversation(DANYLO)
        server.put(id, DANYLO.id, "1", "Hi")
        server.put(id, ME, "2", "Hello")
        server.put(id, DANYLO.id, "3", "How are you?", replyToId = "2")
        server.react(id, ME, "3", "👍")
        server.readByMe(id, server.messages(id).first { it.id == "1" }.sentAt)
        server.readByThem(id)

        chat.syncAll()

        val messages = chat.messages(ConversationId(id))
        assertEquals(listOf("How are you?", "Hello", "Hi"), messages.map { it.text })
        assertEquals(MessageAuthor.Me(MessageStatus.Read), messages[1].author)
        assertEquals(MessageAuthor.Other(ContactId(DANYLO.id), DANYLO.name), messages[2].author)
        assertEquals("Hello", messages[0].quote?.text)
        assertEquals(listOf(Reaction("👍", 1, isMine = true)), messages[0].reactions)
        assertEquals(1, repository.observeUnreadCount().first())
        assertEquals(DANYLO.name, repository.observeConversations().first().single().title)
    }

    @Test
    fun aPullBringsWhatIsNew() = runTest {
        val id = server.addConversation(DANYLO)
        server.put(id, DANYLO.id, "1", "Hi")

        assertEquals(Outcome.Success(Unit), repository.refresh())

        assertEquals(listOf("Hi"), chat.messages(ConversationId(id)).map { it.text })
    }

    @Test
    fun aLongHistoryComesInPages() = runTest {
        val id = server.addConversation(DANYLO)
        repeat(25) { server.put(id, DANYLO.id, "$it", "text $it") }
        server.pageSize = 10

        chat.syncAll()
        assertEquals(3, server.changesRequests)
        assertEquals(25, chat.messages(ConversationId(id)).size)

        chat.syncAll()
        assertEquals(3, server.changesRequests)
    }

    @Test
    fun changesOfTheOtherPersonArriveInTheirMessages() = runTest {
        val id = chat.addPerson()
        chat.receive(id, "1", "Helo")
        server.put(id.value, DANYLO.id, "1", "Hello")
        server.react(id.value, DANYLO.id, "1", "🙏")
        chat.syncAll()
        val edited = chat.messages(id).single()
        assertEquals("Hello" to true, edited.text to edited.isEdited)
        assertEquals(listOf(Reaction("🙏", 1, isMine = false)), edited.reactions)

        server.delete(id.value, "1")
        chat.syncAll()

        val deleted = chat.messages(id).single()
        assertTrue(deleted.isDeleted && deleted.text.isEmpty() && deleted.reactions.isEmpty())
        assertEquals(0, repository.observeUnreadCount().first())
    }

    @Test
    fun whatIsNotSentYetIsNotOverwritten() = runTest {
        val id = chat.addPerson()
        repository.sendMessage(id, "Helo")
        chat.outbox.sendQueued()
        chat.receive(id, "theirs", "Hi")
        val mine = chat.messages(id).last().id
        repository.editMessage(mine, "Hello")
        repository.react(MessageId("theirs"), "👍")
        server.react(id.value, DANYLO.id, mine.value, "😂")
        server.react(id.value, DANYLO.id, "theirs", "❤️")

        chat.syncAll()

        val (theirs, hello) = chat.messages(id)
        assertEquals("Hello" to listOf(Reaction("😂", 1, isMine = false)), hello.text to hello.reactions)
        assertEquals(
            setOf(Reaction("👍", 1, isMine = true), Reaction("❤️", 1, isMine = false)),
            theirs.reactions.toSet(),
        )
        repository.deleteMessage(mine)
        server.react(id.value, DANYLO.id, mine.value, "👍")
        chat.syncAll()
        assertTrue(chat.messages(id).last().isDeleted)
    }

    @Test
    fun theServersTimeOrdersTheMessages() = runTest {
        val id = chat.addPerson()
        chat.clock += 5.hours
        repository.sendMessage(id, "from a phone whose clock is ahead")
        chat.clock += (-5).hours
        chat.outbox.sendQueued()

        chat.receive(id, "answer", "Sure")

        assertEquals("Sure", chat.messages(id).first().text)
    }

    @Test
    fun aMessageWhoseAnswerGotLostIsNotDoubled() = runTest {
        val id = chat.addPerson()
        repository.sendMessage(id, "Hi")
        server.losesAnswers = true
        chat.outbox.sendQueued()
        assertEquals(MessageStatus.Sending, chat.messages(id).single().status)

        chat.syncAll()
        assertEquals(MessageStatus.Sent, chat.messages(id).single().status)

        server.losesAnswers = false
        chat.outbox.sendQueued()
        chat.syncAll()
        assertEquals(1, chat.messages(id).size)
    }

    @Test
    fun readOnAnotherDeviceIsReadHere() = runTest {
        val id = chat.addPerson()
        chat.receive(id, "1", "One")
        chat.receive(id, "2", "Two")
        assertEquals(2, repository.observeUnreadCount().first())

        server.readByMe(id.value, server.messages(id.value).first { it.id == "1" }.sentAt)
        chat.syncAll()

        assertEquals(1, repository.observeUnreadCount().first())
    }

    @Test
    fun aDeletedAccountTakesItsConversationAndContactAway() = runTest {
        val danylo = chat.addPerson()
        val marta = chat.addPerson(MARTA)
        chat.receive(danylo, "1", "Hi")
        server.put(marta.value, MARTA.id, "2", "Hi")
        chat.syncAll()
        server.deleteConversation(danylo.value)
        chat.syncAll()
        assertEquals(listOf(MARTA.name), repository.observeContacts().first().map { it.name })

        server.deleteConversation(marta.value)
        chat.sync.sync(ME, marta.value)

        assertNull(repository.observeConversation(marta).first())
        assertTrue(repository.observeContacts().first().isEmpty())
    }

    @Test
    fun aPersonAddedDuringTheRequestStays() = runTest {
        server.onRequest = {
            server.onRequest = {}
            chat.addPerson()
        }

        chat.syncAll()

        assertEquals(1, repository.observeContacts().first().size)
    }

    @Test
    fun nothingIsWrittenAfterASignOut() = runTest {
        val id = server.addConversation(DANYLO)
        server.put(id, DANYLO.id, "1", "Hi")
        var requests = 0
        server.onRequest = { if (++requests == 2) chat.currentUser.id.value = "someone else" }

        chat.syncAll()

        assertTrue(repository.observeContacts().first().isEmpty())
        assertTrue(chat.messages(ConversationId(id)).isEmpty())
    }
}
