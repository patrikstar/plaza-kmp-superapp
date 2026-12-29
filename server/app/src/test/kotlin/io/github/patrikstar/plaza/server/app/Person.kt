package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.feature.auth.contract.ChallengeResponse
import io.github.patrikstar.plaza.feature.auth.contract.SessionResponse
import io.github.patrikstar.plaza.feature.auth.contract.SignInRequest
import io.github.patrikstar.plaza.feature.auth.contract.SignUpRequest
import io.github.patrikstar.plaza.feature.auth.contract.VerifyCodeRequest
import io.github.patrikstar.plaza.shared.contract.LiveApi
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
import io.ktor.http.content.ByteArrayContent
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import org.testcontainers.containers.GenericContainer

/** Someone with an account and the app signed in to it. */
internal class Person(
    private val server: ApplicationTestBuilder,
    private val mailbox: Mailbox,
    val id: String,
    private val token: String,
) {
    /** Another person on the same server. */
    suspend fun signUp(name: String, email: String = emailOf(name)): Person = server.signUp(mailbox, name, email)

    suspend fun call(method: HttpMethod, path: String, body: Any? = null): HttpResponse = server.client.request(path) {
        this.method = method
        bearerAuth(token)
        if (body != null) {
            contentType(ContentType.Application.Json)
            setBody(encodeBody(body))
        }
    }

    suspend fun upload(path: String, body: ByteArray, type: ContentType): HttpResponse = server.client.request(path) {
        method = HttpMethod.Put
        bearerAuth(token)
        setBody(ByteArrayContent(body, type))
    }

    suspend fun connect(): DefaultClientWebSocketSession = server.createClient { install(WebSockets) }
        .webSocketSession(LiveApi.PATH) { bearerAuth(token) }

    companion object {
        const val PASSWORD = "correct horse"
    }
}

/** Where the codes arrive. */
internal fun interface Mailbox {
    fun lastCode(): String
}

internal suspend fun ApplicationTestBuilder.signUp(mailpit: GenericContainer<*>, name: String): Person =
    signUp(Mailbox { mailpit.lastCode() }, name)

internal suspend fun ApplicationTestBuilder.signUp(
    mailbox: Mailbox,
    name: String,
    email: String = emailOf(name),
): Person {
    val challenge = post<ChallengeResponse>("/v1/auth/sign-up", signUpRequest(name, email))
    return enterCode(mailbox, challenge)
}

internal suspend fun ApplicationTestBuilder.signIn(mailbox: Mailbox, email: String): Person =
    enterCode(mailbox, post<ChallengeResponse>("/v1/auth/sign-in", SignInRequest(email, Person.PASSWORD)))

private suspend fun ApplicationTestBuilder.enterCode(mailbox: Mailbox, challenge: ChallengeResponse): Person {
    val session = post<SessionResponse>(verify(challenge), VerifyCodeRequest(mailbox.lastCode(), "Pixel"))
    return Person(this, mailbox, session.user.id, session.tokens.accessToken)
}

private fun emailOf(name: String) = "${name.lowercase()}@example.com"

internal fun signUpRequest(firstName: String, email: String) = SignUpRequest(
    firstName = firstName,
    lastName = "Koval",
    birthDate = "1990-12-31",
    country = "UA",
    phone = "+380501234567",
    email = email,
    password = Person.PASSWORD,
)

internal suspend fun HttpResponse.expect(status: HttpStatusCode) = assertEquals(status, this.status, bodyAsText())

internal suspend inline fun <reified T> HttpResponse.read(): T {
    expect(HttpStatusCode.OK)
    return Json.decodeFromString(bodyAsText())
}

internal suspend fun DefaultClientWebSocketSession.nextText(): String =
    withTimeout(5.seconds) { (incoming.receive() as Frame.Text).readText() }
