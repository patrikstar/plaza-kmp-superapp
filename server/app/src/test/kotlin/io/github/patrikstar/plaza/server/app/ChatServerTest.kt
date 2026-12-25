package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.feature.chat.contract.AddPersonRequest
import io.github.patrikstar.plaza.feature.chat.contract.ChangesResponse
import io.github.patrikstar.plaza.feature.chat.contract.ChatApiErrorCodes
import io.github.patrikstar.plaza.feature.chat.contract.ConversationResponse
import io.github.patrikstar.plaza.feature.chat.contract.ConversationsResponse
import io.github.patrikstar.plaza.feature.chat.contract.LiveSignal
import io.github.patrikstar.plaza.feature.chat.contract.MessageRequest
import io.github.patrikstar.plaza.feature.chat.contract.MessageResponse
import io.github.patrikstar.plaza.feature.chat.contract.ReactionRequest
import io.github.patrikstar.plaza.feature.chat.contract.ReactionResponse
import io.github.patrikstar.plaza.feature.chat.contract.ReadRequest
import io.github.patrikstar.plaza.feature.profile.contract.DeleteProfileRequest
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** Two people write to each other through the real server and PostgreSQL. Needs Docker. */
class ChatServerTest {

    @Test
    fun aPersonIsAddedByEmailAndTheOtherSideHearsWithTheFirstMessage() = chat { olena, taras ->
        val conversation = olena.add(" TARAS@example.com ")

        assertEquals("Taras Koval" to "taras@example.com", conversation.person.name to conversation.person.email)
        assertEquals(listOf(conversation), olena.conversations())
        assertEquals(emptyList(), taras.conversations())

        olena.send(conversation, "Hi")

        val seenByTaras = taras.conversations().single()
        assertEquals(conversation.id to "Olena Koval", seenByTaras.id to seenByTaras.person.name)
        assertEquals(conversation.id, taras.add("olena@example.com").id)
    }

    @Test
    fun aPersonMetElsewhereIsWrittenToWithoutAnyEmail() = chat { olena, taras ->
        val conversation = olena.open(taras.id)

        assertEquals("Taras Koval" to null, conversation.person.name to conversation.person.email)
        assertEquals(conversation, olena.open(taras.id))
        assertEquals(emptyList(), taras.conversations())

        olena.send(conversation, "Is it still for sale?")

        assertNull(taras.conversations().single().person.email)
        assertEquals(conversation.id, taras.open(olena.id).id)
    }

    @Test
    fun onlyWhoTypedAnEmailSeesIt() = chat { olena, taras ->
        val conversation = olena.open(taras.id)

        assertEquals("taras@example.com", olena.add("taras@example.com").person.email)
        assertEquals("taras@example.com", olena.open(taras.id).person.email)
        olena.send(conversation, "Hi")
        assertNull(taras.conversations().single().person.email)
    }

    @Test
    fun onlySomeoneElseWithAnAccountCanBeWrittenTo() = chat { olena, _ ->
        val nobody = olena.call(HttpMethod.Post, personPath(UUID.randomUUID().toString()))
        assertProblem(nobody, HttpStatusCode.NotFound, ChatApiErrorCodes.PERSON_NOT_FOUND)
        val notAnId = olena.call(HttpMethod.Post, personPath("1"))
        assertProblem(notAnId, HttpStatusCode.BadRequest, ApiErrorCodes.REQUEST_MALFORMED)
        val myself = olena.call(HttpMethod.Post, personPath(olena.id))
        assertProblem(myself, HttpStatusCode.Conflict, ChatApiErrorCodes.PERSON_IS_ME)

        // The same limit as for adding by email: 20 together.
        val byEmail = List(10) { olena.call(HttpMethod.Post, CONVERSATIONS, AddPersonRequest("a$it@b.cd")).status }
        val byId = List(10) { olena.call(HttpMethod.Post, personPath(UUID.randomUUID().toString())).status }
        assertEquals(HttpStatusCode.NotFound, byEmail.last())
        assertEquals(HttpStatusCode.TooManyRequests, byId.last())
    }

    @Test
    fun onlySomeoneElseWithAnAccountCanBeAdded() = chat { olena, _ ->
        assertProblem(
            olena.call(HttpMethod.Post, CONVERSATIONS, AddPersonRequest("nobody@example.com")),
            HttpStatusCode.NotFound,
            ChatApiErrorCodes.PERSON_NOT_FOUND,
        )
        assertProblem(
            olena.call(HttpMethod.Post, CONVERSATIONS, AddPersonRequest("olena@example.com")),
            HttpStatusCode.Conflict,
            ChatApiErrorCodes.PERSON_IS_ME,
        )
        val statuses = List(25) { olena.call(HttpMethod.Post, CONVERSATIONS, AddPersonRequest("a$it@b.cd")).status }
        assertEquals(HttpStatusCode.TooManyRequests, statuses.last())
    }

    @Test
    fun aRepeatedSendIsOneMessageAndAnotherTextIsAnEdit() = chat { olena, taras ->
        val conversation = olena.add("taras@example.com")
        val id = UUID.randomUUID().toString()

        val first = olena.send(conversation, " Helo ", id)
        assertEquals(first, olena.send(conversation, "Helo", id))
        assertEquals("Helo" to false, first.text to first.isEdited)

        val edited = olena.send(conversation, "Hello", id)
        assertEquals(first.copy(text = "Hello", isEdited = true, version = first.version + 1), edited)
        assertEquals(listOf(edited), taras.changes(conversation).messages)
        assertEquals(emptyList(), taras.changes(conversation, after = edited.version).messages)
    }

    @Test
    fun aDeletedMessageKeepsItsPlaceWithoutTextAndReactions() = chat { olena, taras ->
        val conversation = olena.add("taras@example.com")
        val message = olena.send(conversation, "Secret")
        taras.react(conversation, message, "👍")
        taras.react(conversation, message, "❤️")
        assertEquals(
            listOf(ReactionResponse(taras.id, "❤️")),
            olena.changes(conversation).messages.single().reactions,
        )

        repeat(2) { olena.call(HttpMethod.Delete, path(conversation, message)).expect(HttpStatusCode.NoContent) }
        taras.react(conversation, message, "👍")
        olena.send(conversation, "Again", message.id)

        val deleted = taras.changes(conversation).messages.single()
        assertEquals("" to true, deleted.text to deleted.isDeleted)
        assertEquals(message.sentAt to emptyList(), deleted.sentAt to deleted.reactions)
    }

    @Test
    fun whatIsReadIsSeenByBothAndNeverGoesBack() = chat { olena, taras ->
        val conversation = olena.add("taras@example.com")
        val first = olena.send(conversation, "One")
        val second = olena.send(conversation, "Two")

        taras.read(conversation, Long.MAX_VALUE)
        taras.read(conversation, first.sentAt)

        assertEquals(second.sentAt, olena.conversations().single().theirReadUpTo)
        assertEquals(second.sentAt, taras.conversations().single().myReadUpTo)
        assertEquals(second.version + 1, olena.conversations().single().version)
    }

    @Test
    fun messagesSentAtOnceGetAnOrderAndNoneIsMissed() = chat { olena, taras ->
        val conversation = olena.add("taras@example.com")
        coroutineScope {
            List(230) { i -> async { (if (i % 2 == 0) olena else taras).send(conversation, "$i") } }.awaitAll()
        }

        val first = taras.changes(conversation)
        assertTrue(first.hasMore)
        val rest = taras.changes(conversation, after = first.messages.last().version)
        assertEquals(false, rest.hasMore)

        val all = first.messages + rest.messages
        assertEquals((1L..230L).toList(), all.map { it.version })
        assertEquals(230, all.map { it.sentAt }.distinct().size)
        assertEquals(all, all.sortedBy { it.sentAt })
    }

    @Test
    fun aStrangerCanNeitherReadNorWrite() = chat { olena, taras ->
        val conversation = olena.add("taras@example.com")
        val message = olena.send(conversation, "Hi")
        val stranger = olena.signUp("Danylo")

        val attempts = listOf(
            stranger.call(HttpMethod.Get, "$CONVERSATIONS/${conversation.id}/changes?after=0"),
            stranger.call(HttpMethod.Put, path(conversation, message), MessageRequest("Ha")),
            stranger.call(HttpMethod.Delete, path(conversation, message)),
        )
        attempts.forEach { assertProblem(it, HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND) }

        val foreignEdit = taras.call(HttpMethod.Put, path(conversation, message), MessageRequest("Ha"))
        assertProblem(foreignEdit, HttpStatusCode.Conflict, ApiErrorCodes.VERSION_CONFLICT)
        val foreignDelete = taras.call(HttpMethod.Delete, path(conversation, message))
        assertProblem(foreignDelete, HttpStatusCode.Conflict, ApiErrorCodes.VERSION_CONFLICT)
        val ownConversation = stranger.add("taras@example.com")
        val takenId = stranger.call(HttpMethod.Put, path(ownConversation, message), MessageRequest("Ha"))
        assertProblem(takenId, HttpStatusCode.Conflict, ApiErrorCodes.VERSION_CONFLICT)
        assertEquals("Hi", olena.changes(conversation).messages.single().text)
    }

    @Test
    fun aBadRequestIsRefused() = chat { olena, _ ->
        val conversation = olena.add("taras@example.com")
        val id = UUID.randomUUID()

        for (text in listOf("  ", "a".repeat(2_001), "a\u0000b")) {
            val answer = olena.call(
                HttpMethod.Put,
                "$CONVERSATIONS/${conversation.id}/messages/$id",
                MessageRequest(text),
            )
            assertProblem(answer, HttpStatusCode.UnprocessableEntity, ApiErrorCodes.VALIDATION_FAILED)
        }
        val notAnId = olena.call(HttpMethod.Put, "$CONVERSATIONS/${conversation.id}/messages/1", MessageRequest("Hi"))
        assertProblem(notAnId, HttpStatusCode.BadRequest, ApiErrorCodes.REQUEST_MALFORMED)
    }

    @Test
    fun changesAndTypingAreSignalledToBothSides() = chat { olena, taras ->
        val conversation = olena.add("taras@example.com")
        val olenaLive = olena.connect()
        val tarasLive = taras.connect()
        assertEquals(LiveSignal.Connected, olenaLive.next())
        assertEquals(LiveSignal.Connected, tarasLive.next())

        // Not to someone who doesn't know about the conversation yet.
        olenaLive.send(Frame.Text(LiveSignal.Typing(conversation.id).encode()))
        olenaLive.send(Frame.Text("""{"type":"from the future"}"""))
        val message = olena.send(conversation, "Hi")

        val changed = LiveSignal.Changed(conversation.id, message.version)
        assertEquals(changed, olenaLive.next())
        assertEquals(changed, tarasLive.next())

        tarasLive.send(Frame.Text(LiveSignal.Typing(conversation.id).encode()))
        assertEquals(LiveSignal.Typing(conversation.id), olenaLive.next())
        olenaLive.close()
        tarasLive.close()
    }

    @Test
    fun deletingAnAccountDeletesItsConversations() = chat { olena, taras ->
        val conversation = olena.add("taras@example.com")
        olena.send(conversation, "Hi")

        olena.call(HttpMethod.Post, "/v1/profile/delete", DeleteProfileRequest(Person.PASSWORD))
            .expect(HttpStatusCode.NoContent)

        assertEquals(emptyList(), taras.conversations())
        val changes = taras.call(HttpMethod.Get, "$CONVERSATIONS/${conversation.id}/changes?after=0")
        assertEquals(HttpStatusCode.NotFound, changes.status)
        assertNotEquals(conversation.id, olena.signUp("Olena").add("taras@example.com").id)
    }

    private suspend fun Person.add(email: String): ConversationResponse =
        call(HttpMethod.Post, CONVERSATIONS, AddPersonRequest(email)).read()

    private suspend fun Person.open(personId: String): ConversationResponse =
        call(HttpMethod.Post, personPath(personId)).read()

    private suspend fun Person.conversations(): List<ConversationResponse> =
        call(HttpMethod.Get, CONVERSATIONS).read<ConversationsResponse>().conversations

    private suspend fun Person.changes(conversation: ConversationResponse, after: Long = 0): ChangesResponse =
        call(HttpMethod.Get, "$CONVERSATIONS/${conversation.id}/changes?after=$after").read()

    private suspend fun Person.send(
        conversation: ConversationResponse,
        text: String,
        id: String = UUID.randomUUID().toString(),
    ): MessageResponse =
        call(HttpMethod.Put, "$CONVERSATIONS/${conversation.id}/messages/$id", MessageRequest(text)).read()

    private suspend fun Person.react(conversation: ConversationResponse, message: MessageResponse, emoji: String?) =
        call(HttpMethod.Put, path(conversation, message) + "/reaction", ReactionRequest(emoji))
            .expect(HttpStatusCode.NoContent)

    private suspend fun Person.read(conversation: ConversationResponse, upTo: Long) =
        call(HttpMethod.Put, "$CONVERSATIONS/${conversation.id}/read", ReadRequest(upTo))
            .expect(HttpStatusCode.NoContent)

    private fun chat(test: suspend (olena: Person, taras: Person) -> Unit) = withPostgres { postgres ->
        withMailpit { mailpit ->
            testApplication {
                serverOn(postgres, mailpit)
                test(signUp(mailpit, "Olena"), signUp(mailpit, "Taras"))
            }
        }
    }

    private companion object {
        const val CONVERSATIONS = "/v1/chat/conversations"

        fun personPath(personId: String) = "/v1/chat/people/$personId/conversation"

        fun path(conversation: ConversationResponse, message: MessageResponse) =
            "$CONVERSATIONS/${conversation.id}/messages/${message.id}"

        suspend fun DefaultClientWebSocketSession.next(): LiveSignal? =
            LiveSignal.decode(nextText())
    }
}
