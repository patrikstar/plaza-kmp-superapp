package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.feature.auth.contract.ChallengeResponse
import io.github.patrikstar.plaza.feature.auth.contract.DeleteAccountRequest
import io.github.patrikstar.plaza.feature.auth.contract.SessionResponse
import io.github.patrikstar.plaza.feature.auth.contract.SignUpRequest
import io.github.patrikstar.plaza.feature.auth.contract.VerifyCodeRequest
import io.github.patrikstar.plaza.feature.chat.contract.AddPersonRequest
import io.github.patrikstar.plaza.feature.chat.contract.ChangesResponse
import io.github.patrikstar.plaza.feature.chat.contract.ChatApi
import io.github.patrikstar.plaza.feature.chat.contract.ChatApiErrorCodes
import io.github.patrikstar.plaza.feature.chat.contract.ConversationResponse
import io.github.patrikstar.plaza.feature.chat.contract.ConversationsResponse
import io.github.patrikstar.plaza.feature.chat.contract.LiveSignal
import io.github.patrikstar.plaza.feature.chat.contract.MessageRequest
import io.github.patrikstar.plaza.feature.chat.contract.MessageResponse
import io.github.patrikstar.plaza.feature.chat.contract.ReactionRequest
import io.github.patrikstar.plaza.feature.chat.contract.ReactionResponse
import io.github.patrikstar.plaza.feature.chat.contract.ReadRequest
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import org.testcontainers.containers.GenericContainer

/** Two people write to each other through the real server and PostgreSQL. Needs Docker. */
class ChatServerTest {

    @Test
    fun aPersonIsAddedByEmailAndTheOtherSideHearsWithTheFirstMessage() = chat { olena, taras ->
        val conversation = olena.add(" TARAS@example.com ")

        assertEquals("Taras" to "taras@example.com", conversation.person.name to conversation.person.email)
        assertEquals(listOf(conversation), olena.conversations())
        assertEquals(emptyList(), taras.conversations())

        olena.send(conversation, "Hi")

        val seenByTaras = taras.conversations().single()
        assertEquals(conversation.id to "Olena", seenByTaras.id to seenByTaras.person.name)
        assertEquals(conversation.id, taras.add("olena@example.com").id)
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

        olena.call(HttpMethod.Post, "/v1/profile/delete", DeleteAccountRequest(PASSWORD))
            .expect(HttpStatusCode.NoContent)

        assertEquals(emptyList(), taras.conversations())
        val changes = taras.call(HttpMethod.Get, "$CONVERSATIONS/${conversation.id}/changes?after=0")
        assertEquals(HttpStatusCode.NotFound, changes.status)
        assertNotEquals(conversation.id, olena.signUp("Olena").add("taras@example.com").id)
    }

    /** A signed-in app. */
    private class Person(
        private val server: ApplicationTestBuilder,
        private val mailpit: GenericContainer<*>,
        val id: String,
        private val token: String,
    ) {
        suspend fun signUp(name: String): Person = signUp(server, mailpit, name)

        suspend fun call(method: HttpMethod, path: String, body: Any? = null): HttpResponse =
            server.client.request(path) {
                this.method = method
                bearerAuth(token)
                if (body != null) {
                    contentType(ContentType.Application.Json)
                    setBody(encodeBody(body))
                }
            }

        suspend fun add(email: String): ConversationResponse =
            call(HttpMethod.Post, CONVERSATIONS, AddPersonRequest(email)).read()

        suspend fun conversations(): List<ConversationResponse> =
            call(HttpMethod.Get, CONVERSATIONS).read<ConversationsResponse>().conversations

        suspend fun changes(conversation: ConversationResponse, after: Long = 0): ChangesResponse =
            call(HttpMethod.Get, "$CONVERSATIONS/${conversation.id}/changes?after=$after").read()

        suspend fun send(
            conversation: ConversationResponse,
            text: String,
            id: String = UUID.randomUUID().toString(),
        ): MessageResponse =
            call(HttpMethod.Put, "$CONVERSATIONS/${conversation.id}/messages/$id", MessageRequest(text)).read()

        suspend fun react(conversation: ConversationResponse, message: MessageResponse, emoji: String?) =
            call(HttpMethod.Put, path(conversation, message) + "/reaction", ReactionRequest(emoji))
                .expect(HttpStatusCode.NoContent)

        suspend fun read(conversation: ConversationResponse, upTo: Long) =
            call(HttpMethod.Put, "$CONVERSATIONS/${conversation.id}/read", ReadRequest(upTo))
                .expect(HttpStatusCode.NoContent)

        suspend fun connect(): DefaultClientWebSocketSession = server.createClient { install(WebSockets) }
            .webSocketSession(ChatApi.LIVE_PATH) { bearerAuth(token) }
    }

    private fun chat(test: suspend (olena: Person, taras: Person) -> Unit) = withPostgres { postgres ->
        withMailpit { mailpit ->
            testApplication {
                serverOn(postgres, mailpit)
                test(signUp(this, mailpit, "Olena"), signUp(this, mailpit, "Taras"))
            }
        }
    }

    private companion object {
        const val CONVERSATIONS = "/v1/chat/conversations"
        const val PASSWORD = "correct horse"

        fun path(conversation: ConversationResponse, message: MessageResponse) =
            "$CONVERSATIONS/${conversation.id}/messages/${message.id}"

        suspend fun signUp(server: ApplicationTestBuilder, mailpit: GenericContainer<*>, name: String): Person {
            val email = "${name.lowercase()}@example.com"
            val challenge = server.post<ChallengeResponse>("/v1/auth/sign-up", SignUpRequest(name, email, PASSWORD))
            val session =
                server.post<SessionResponse>(verify(challenge), VerifyCodeRequest(mailpit.lastCode(), "Pixel"))
            return Person(server, mailpit, session.profile.id, session.tokens.accessToken)
        }

        suspend fun HttpResponse.expect(status: HttpStatusCode) = assertEquals(status, this.status, bodyAsText())

        suspend inline fun <reified T> HttpResponse.read(): T {
            expect(HttpStatusCode.OK)
            return Json.decodeFromString(bodyAsText())
        }

        suspend fun DefaultClientWebSocketSession.next(): LiveSignal? =
            withTimeout(5.seconds) { LiveSignal.decode((incoming.receive() as Frame.Text).readText()) }
    }
}
