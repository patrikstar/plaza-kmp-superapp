package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.feature.chat.data.FakeChatServer.Companion.DANYLO
import io.github.patrikstar.plaza.feature.chat.data.FakeChatServer.Companion.MARTA
import io.github.patrikstar.plaza.feature.chat.domain.ChatErrorCodes
import io.github.patrikstar.plaza.feature.chat.domain.Contact
import io.github.patrikstar.plaza.feature.chat.domain.ContactId
import io.github.patrikstar.plaza.feature.chat.domain.ConversationId
import io.github.patrikstar.plaza.feature.chat.domain.MessageId
import io.github.patrikstar.plaza.feature.chat.domain.MessageStatus
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class RoomChatRepositoryTest {

    private val chat = ChatFixture()
    private val repository = chat.repository

    @AfterTest
    fun close() = chat.database.close()

    @Test
    fun aPersonAddedByEmailIsAContactAndIsListedFromTheFirstMessage() = runTest {
        val id = repository.addPerson(" danylo@example.com ").getOrThrow()

        assertEquals(
            listOf(Contact(ContactId(DANYLO.id), DANYLO.name, DANYLO.email)),
            repository.observeContacts().first(),
        )
        assertEquals(id, repository.openDirectChat(ContactId(DANYLO.id)).getOrThrow())
        assertEquals(DANYLO.name, repository.observeConversation(id).first()?.title)
        assertTrue(repository.observeConversations().first().isEmpty())

        repository.sendMessage(id, "  Hi Danylo  ")
        val listed = repository.observeConversations().first().single()
        assertEquals(id to "Hi Danylo", listed.id to listed.lastMessage?.text)
    }

    @Test
    fun addingThePersonAgainKeepsTheConversation() = runTest {
        val id = chat.addPerson()
        chat.receive(id, "1", "Hi")

        assertEquals(id, chat.addPerson())

        assertEquals(listOf("Hi"), chat.messages(id).map { it.text })
        val requests = chat.server.changesRequests
        chat.syncAll()
        assertEquals(requests, chat.server.changesRequests)
    }

    @Test
    fun anEmailWithoutAnAccountAddsNobody() = runTest {
        val outcome = repository.addPerson("nobody@example.com")

        assertEquals(ChatErrorCodes.PERSON_NOT_FOUND, assertIs<Outcome.Failure>(outcome).error.code)
        assertTrue(repository.observeContacts().first().isEmpty())
    }

    @Test
    fun anUnknownConversationIsNull() = runTest {
        assertNull(repository.observeConversation(ConversationId("gone")).first())
    }

    @Test
    fun anUnknownContactIsNotFound() = runTest {
        val outcome = repository.openDirectChat(ContactId("nobody"))

        assertEquals(ChatErrorCodes.PERSON_NOT_FOUND, assertIs<Outcome.Failure>(outcome).error.code)
    }

    @Test
    fun aPersonMetElsewhereIsAskedForOnceAndHasNoEmail() = runTest {
        val directChats = RepositoryDirectChats(repository)

        val id = directChats.open(DANYLO.id).getOrThrow()

        assertEquals(id, directChats.open(DANYLO.id).getOrThrow())
        assertEquals(1, chat.server.openRequests)
        assertEquals(
            listOf(Contact(ContactId(DANYLO.id), DANYLO.name, email = null)),
            repository.observeContacts().first(),
        )
        assertTrue(repository.observeConversations().first().isEmpty())
    }

    @Test
    fun pagesGoFromTheNewestWithoutGapsOrRepeats() = runTest {
        val id = chat.addPerson()
        repeat(20) { chat.server.put(id.value, DANYLO.id, "$it", "text $it") }
        chat.syncAll()
        val all = chat.messages(id)

        val paged = buildList {
            var page = repository.messagesPage(id, after = null, limit = 7).getOrThrow()
            addAll(page.messages)
            while (true) {
                page = repository.messagesPage(id, page.next ?: break, limit = 7).getOrThrow()
                addAll(page.messages)
            }
        }

        assertEquals(all, paged)
        assertEquals("text 19", paged.first().text)
    }

    @Test
    fun messagesInOneMillisecondKeepTheirOrder() = runTest {
        val id = chat.addPerson()

        listOf("one", "two", "three").forEach { repository.sendMessage(id, it) }

        assertEquals(listOf("three", "two", "one"), chat.messages(id).take(3).map { it.text })
    }

    @Test
    fun aClockSetBackStillAddsAtTheEnd() = runTest {
        val id = chat.addPerson()
        repository.sendMessage(id, "before")
        chat.clock += (-5).hours

        repository.sendMessage(id, "after")

        assertEquals("after", chat.messages(id).first().text)
    }

    @Test
    fun blankTextIsRefused() = runTest {
        val id = chat.addPerson()

        assertIs<Outcome.Failure>(repository.sendMessage(id, "  \n "))
    }

    @Test
    fun readingIsToldOncePerConversation() = runTest {
        val danylo = chat.addPerson()
        val marta = chat.addPerson(MARTA)
        chat.server.put(marta.value, MARTA.id, "m", "Hey")
        chat.receive(danylo, "1", "One")
        chat.server.errorFor = { offline }
        repository.markRead(danylo)
        chat.receive(danylo, "2", "Two")
        repeat(2) { repository.markRead(danylo) }

        assertEquals(0, repository.observeUnreadCount(danylo).first())
        assertEquals(1, repository.observeUnreadCount().first())
        assertEquals(1, chat.dao.observeOutboxSize().first())
        chat.server.errorFor = { null }
        chat.outbox.sendQueued()

        val newest = chat.server.messages(danylo.value).maxOf { it.sentAt }
        assertEquals(newest, chat.server.conversation(danylo.value).myReadUpTo)
        assertEquals(0, chat.server.conversation(marta.value).myReadUpTo)
    }

    @Test
    fun typingPeopleHaveNames() = runTest {
        val id = chat.addPerson()

        chat.typing.set(id.value, DANYLO.id, isTyping = true)

        assertEquals(mapOf(id to listOf(DANYLO.name)), repository.observeTyping().first())
    }

    @Test
    fun aFailedMessageSentAgainMovesToTheEnd() = runTest {
        val id = chat.addPerson()
        chat.server.errorFor = { AppError("chat.refused") }
        repository.sendMessage(id, "failed")
        chat.outbox.sendQueued()
        chat.receive(id, "m1", "Hey")
        val failed = chat.messages(id).first { it.status == MessageStatus.Failed }

        repository.retryMessage(failed.id)
        repository.retryMessage(failed.id)

        val newest = chat.messages(id).first()
        assertEquals(failed.id, newest.id)
        assertEquals(MessageStatus.Sending, newest.status)
        assertEquals(1, chat.dao.observeOutboxSize().first())
    }

    @Test
    fun retryingAMessageThatIsGoneFails() = runTest {
        assertIs<Outcome.Failure>(repository.retryMessage(MessageId("gone")))
    }
}
