package io.github.patrikstar.plaza.feature.chat.data

import app.cash.turbine.test
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.feature.chat.data.ChatFixture.Companion.LVIV
import io.github.patrikstar.plaza.feature.chat.data.ChatFixture.Companion.LVIV_CHAT
import io.github.patrikstar.plaza.feature.chat.domain.ContactId
import io.github.patrikstar.plaza.feature.chat.domain.ConversationId
import io.github.patrikstar.plaza.feature.chat.domain.MessageAuthor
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
    fun startsWithTheDemoChatsLatestFirst() = runTest {
        val chats = repository.observeConversations().first()

        assertEquals(listOf("Kateryna Moroz", "Marta Shevchenko", "Danylo Koval"), chats.map { it.title })
        assertEquals(listOf(DemoChats.UNREAD_FROM_KATERYNA, 0, 0), chats.map { it.unreadCount })
        assertEquals("Can you pick it up this evening?", chats.first().lastMessage?.text)
    }

    @Test
    fun demoChatsAreAddedOncePerInstall() = runTest {
        val before = repository.observeConversations().first()
        chat.clock += 5.hours

        assertEquals(before, chat.repository().observeConversations().first())
    }

    @Test
    fun demoChatsComeBackAfterTheDatabaseIsEmptied() = runTest {
        val before = repository.observeConversations().first()

        chat.database.clearAllTables()

        assertEquals(before, repository.observeConversations().first())
    }

    @Test
    fun aGroupWithoutMessagesComesLast() = runTest {
        chat.groupChats.update()

        val last = repository.observeConversations().first().last()

        assertEquals("Weekend in Lviv", last.title)
        assertTrue(last.isGroup)
        assertNull(last.lastMessage)
    }

    @Test
    fun aGroupMadeAMomentAgoOpensAtOnce() = runTest {
        repository.observeConversation(LVIV_CHAT).test {
            val conversation = awaitItem()

            assertEquals("Weekend in Lviv", conversation?.title)
            assertEquals(listOf("Olena", "Taras"), conversation?.participants)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anUnknownConversationIsNull() = runTest {
        assertNull(repository.observeConversation(ConversationId("gone")).first())
    }

    @Test
    fun aRemovedMemberLeavesTheChatButTheirMessagesStay() = runTest {
        chat.groupChats.update()
        val olena = chat.dao.splitContacts().first { it.name == "Olena" }.id
        chat.receiver.receive(ChatEvent.MessageReceived(LVIV_CHAT.value, "m1", olena, "Hi all"))

        chat.split.value = listOf(
            LVIV.copy(members = LVIV.members.map { if (it.id == "olena") it.copy(isRemoved = true) else it }),
        )
        chat.groupChats.update()

        assertEquals(listOf("Taras"), repository.observeConversation(LVIV_CHAT).first()?.participants)
        assertEquals(MessageAuthor.Other(ContactId(olena), "Olena"), chat.messages(LVIV_CHAT).single().author)
    }

    @Test
    fun aRenamedGroupAndMemberKeepTheirChatAndContact() = runTest {
        chat.groupChats.update()
        val before = chat.dao.splitContacts().map { it.id }

        chat.split.value = listOf(
            LVIV.copy(groupName = "Lviv", members = LVIV.members.map { it.copy(name = it.name + "!") }),
        )
        chat.groupChats.update()

        assertEquals(before, chat.dao.splitContacts().map { it.id })
        val conversation = repository.observeConversation(LVIV_CHAT).first()
        assertEquals("Lviv", conversation?.title)
        assertEquals(listOf("Olena!", "Taras!"), conversation?.participants)
    }

    @Test
    fun contactsAreDemoAndSplitPeopleByName() = runTest {
        chat.groupChats.update()

        val contacts = repository.observeContacts().first()

        assertEquals(
            listOf("Danylo Koval", "Kateryna Moroz", "Marta Shevchenko", "Olena", "Taras"),
            contacts.map { it.name },
        )
        assertEquals(listOf(null, null, null, "Weekend in Lviv", "Weekend in Lviv"), contacts.map { it.groupName })
    }

    @Test
    fun aDirectChatIsListedFromItsFirstMessage() = runTest {
        chat.groupChats.update()
        val olena = repository.observeContacts().first().first { it.name == "Olena" }

        val id = repository.openDirectChat(olena.id).getOrThrow()
        assertTrue(repository.observeConversations().first().none { it.id == id })

        repository.sendMessage(id, "  Hi Olena  ")
        val listed = repository.observeConversations().first().first()
        assertEquals(id, listed.id)
        assertEquals("Hi Olena", listed.lastMessage?.text)
    }

    @Test
    fun openingTheSamePersonAgainKeepsTheConversation() = runTest {
        repository.observeConversations().first()
        val id = chat.openDirectChat()
        val before = chat.messages(id)

        assertEquals(id, chat.openDirectChat())
        assertEquals(before, chat.messages(id))
    }

    @Test
    fun anUnknownContactIsNotFound() = runTest {
        val outcome = repository.openDirectChat(ContactId("nobody"))

        assertEquals(CommonErrorCodes.NOT_FOUND, assertIs<Outcome.Failure>(outcome).error.code)
    }

    @Test
    fun pagesGoFromTheNewestWithoutGapsOrRepeats() = runTest {
        repository.observeConversations().first()
        val id = chat.openDirectChat("demo-marta")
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
        assertEquals("See you there", paged.first().text)
    }

    @Test
    fun messagesInOneMillisecondKeepTheirOrder() = runTest {
        repository.observeConversations().first()
        val id = chat.openDirectChat()

        listOf("one", "two", "three").forEach { repository.sendMessage(id, it) }

        assertEquals(listOf("three", "two", "one"), chat.messages(id).take(3).map { it.text })
    }

    @Test
    fun aClockSetBackStillAddsAtTheEnd() = runTest {
        repository.observeConversations().first()
        val id = chat.openDirectChat()
        repository.sendMessage(id, "before")
        chat.clock += (-5).hours

        repository.sendMessage(id, "after")

        assertEquals("after", chat.messages(id).first().text)
    }

    @Test
    fun blankTextIsRefused() = runTest {
        repository.observeConversations().first()
        val id = chat.openDirectChat()

        assertIs<Outcome.Failure>(repository.sendMessage(id, "  \n "))
    }

    @Test
    fun readingClearsOnlyThatConversation() = runTest {
        repository.observeConversations().first()
        val danylo = chat.openDirectChat("demo-danylo")
        chat.receiver.receive(ChatEvent.MessageReceived(danylo.value, "m1", "demo-danylo", "Hey"))
        assertEquals(DemoChats.UNREAD_FROM_KATERYNA + 1, repository.observeUnreadCount().first())

        repository.markRead(danylo)

        assertEquals(0, repository.observeUnreadCount(danylo).first())
        assertEquals(DemoChats.UNREAD_FROM_KATERYNA, repository.observeUnreadCount().first())
    }

    @Test
    fun aFailedMessageSentAgainMovesToTheEnd() = runTest {
        repository.observeConversations().first()
        val id = chat.openDirectChat()
        chat.remote.answer = { Outcome.Failure(AppError("chat.refused")) }
        repository.sendMessage(id, "failed")
        chat.outbox.sendQueued()
        chat.receiver.receive(ChatEvent.MessageReceived(id.value, "m1", "demo-danylo", "Hey"))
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

    @Test
    fun typingPeopleHaveNames() = runTest {
        repository.observeConversations().first()
        val id = chat.openDirectChat()

        chat.receiver.receive(ChatEvent.TypingChanged(id.value, "demo-danylo", isTyping = true))
        assertEquals(mapOf(id to listOf("Danylo Koval")), repository.observeTyping().first())

        chat.receiver.receive(ChatEvent.MessageReceived(id.value, "m1", "demo-danylo", "Hey"))
        assertEquals(emptyMap(), repository.observeTyping().first())
    }
}
