package io.github.patrikstar.plaza.feature.auth.data

import androidx.datastore.core.DataStore
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.network.DemoServer
import io.github.patrikstar.plaza.core.network.LiveSocket
import io.github.patrikstar.plaza.core.network.ServerAddress
import io.github.patrikstar.plaza.core.network.networkCall
import io.github.patrikstar.plaza.core.network.plazaHttpClient
import io.github.patrikstar.plaza.core.network.serverHttpClient
import io.github.patrikstar.plaza.core.network.signedInServerClient
import io.github.patrikstar.plaza.feature.auth.domain.ChallengeId
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpResponseData
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.time.TestTimeSource
import kotlinx.io.IOException

/** The whole data layer against [FakeServer], with what the app keeps on the device in memory. */
internal class AuthFixture(
    val file: DataStore<StoredSession> = InMemoryDataStore(StoredSession.SignedOut),
) {
    val server = FakeServer()
    val time = TestTimeSource()
    var erasedCount = 0

    /** What a demo did, in order. */
    val demoSteps = mutableListOf<String>()
    private val demoServer = object : DemoServer {
        override val engine = MockEngine { respond("demo") }
        override val live = LiveSocket { _, _ -> }

        override suspend fun restart() {
            demoSteps += "restart"
        }
    }

    private val address = ServerAddress("http://localhost:8080")
    private val authServer = AuthServer(serverHttpClient(server.engine, address))
    val store = SessionStore(file, authServer)

    val client = signedInServerClient(
        server.engine,
        address,
        store,
        demo = { plazaHttpClient(demoServer.engine).takeIf { store.isDemo } },
    )

    val repository = ServerAuthRepository(
        server = authServer,
        client = client,
        store = store,
        localData = { erasedCount++ },
        demoServer = demoServer,
        demoData = { demoSteps += "fill" },
        deviceName = "Test phone",
        timeSource = time,
    )

    suspend fun signIn() {
        repository.signIn("demo@plaza.dev", "plaza-demo")
        repository.verifyCode(ChallengeId(FakeServer.CHALLENGE), FakeServer.CODE)
    }

    /** Any request as the signed-in user: how the app finds out what became of the session. */
    suspend fun askServer(): Outcome<Unit> = networkCall { client.http.get("/v1/profile") }
}

/** Answers like the real one (`server/auth`), as far as the app can tell: exact JSON, statuses and codes. */
internal class FakeServer {
    /** `POST /v1/auth/sign-in {"email":…}`, in order. */
    val requests = mutableListOf<String>()

    var userId = "user-1"
    var isDown = false
    var canReset = true

    /** The only access and refresh tokens it takes. `null`: the session is over. */
    var accessToken = "access-1"
    var refreshToken: String? = "refresh-1"
    private var refreshCount = 1

    val engine = MockEngine { request ->
        if (isDown) throw IOException("Connection refused")
        val path = request.url.encodedPath
        val body = request.body.toByteArray().decodeToString()
        requests += "${request.method.value} $path $body".trim()
        when (path) {
            "/v1/auth/sign-in" ->
                if ("plaza-demo" in
                    body
                ) {
                    challenge()
                } else {
                    problem(HttpStatusCode.Unauthorized, "auth.credentials.invalid")
                }
            "/v1/auth/sign-up", "/v1/auth/password-reset", "/v1/auth/challenges/$CHALLENGE/resend" -> challenge()
            "/v1/auth/challenges/$CHALLENGE/verify" -> if (CODE in body) {
                json("""{"profile":${user()},"tokens":${tokens()}}""")
            } else {
                problem(HttpStatusCode.UnprocessableEntity, "auth.otp.invalid")
            }
            "/v1/auth/password-reset/$CHALLENGE/verify" -> if (CODE in body) {
                json("""{"resetToken":"$RESET_TOKEN","expiresInSeconds":600}""")
            } else {
                problem(HttpStatusCode.BadRequest, "auth.otp.invalid")
            }
            "/v1/auth/password-reset/complete" -> if (canReset) {
                json("""{"profile":${user()},"tokens":${tokens()}}""")
            } else {
                problem(HttpStatusCode.BadRequest, "auth.password_reset.expired")
            }
            "/v1/auth/password" -> when {
                request.headers[HttpHeaders.Authorization] != "Bearer $accessToken" ->
                    problem(HttpStatusCode.Unauthorized, "auth.token.invalid")
                "\"currentPassword\":\"plaza-demo\"" in body -> respond("", HttpStatusCode.NoContent)
                else -> problem(HttpStatusCode.Forbidden, "auth.credentials.invalid")
            }
            "/v1/auth/refresh" -> refresh(body)
            "/v1/profile" -> if (request.headers[HttpHeaders.Authorization] == "Bearer $accessToken") {
                json(user())
            } else {
                problem(HttpStatusCode.Unauthorized, "auth.token.invalid")
            }
            else -> problem(HttpStatusCode.NotFound, "common.resource.not_found")
        }
    }

    /** What 15 minutes do. */
    fun expireAccessToken() {
        accessToken = "nobody has this one"
    }

    private fun MockRequestHandleScope.refresh(body: String): HttpResponseData {
        val isKnown = refreshToken?.let { "\"$it\"" in body } ?: false
        if (!isKnown) return problem(HttpStatusCode.Unauthorized, "auth.session.revoked")
        refreshCount++
        accessToken = "access-$refreshCount"
        refreshToken = "refresh-$refreshCount"
        return json(tokens())
    }

    private fun user() = """{"id":"$userId","name":"Demo User","email":"demo@plaza.dev","country":"UA"}"""

    private fun tokens() =
        """{"accessToken":"$accessToken","accessExpiresInSeconds":900,"refreshToken":"$refreshToken"}"""

    private fun MockRequestHandleScope.challenge() =
        json("""{"challengeId":"$CHALLENGE","codeLength":6,"expiresInSeconds":300,"resendInSeconds":30}""")

    private fun MockRequestHandleScope.json(body: String) =
        respond(body, headers = headersOf(HttpHeaders.ContentType, "application/json"))

    private fun MockRequestHandleScope.problem(status: HttpStatusCode, code: String) = respond(
        """{"type":"about:blank","title":"","status":${status.value},"code":"$code"}""",
        status,
        headersOf(HttpHeaders.ContentType, "application/problem+json"),
    )

    companion object {
        const val CHALLENGE = "challenge-1"
        const val CODE = "123456"
        const val RESET_TOKEN = "reset-1"
    }
}
