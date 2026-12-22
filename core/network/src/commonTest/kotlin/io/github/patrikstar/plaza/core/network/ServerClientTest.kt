package io.github.patrikstar.plaza.core.network

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

class ServerClientTest {

    private val sentTokens = mutableListOf<String?>()

    /** Accepts [valid] only, and answers with the token it got. */
    private fun server(valid: String) = MockEngine { request ->
        val token = request.headers[HttpHeaders.Authorization]
        sentTokens += token
        if (token == "Bearer $valid") {
            respond("${request.url}")
        } else {
            val problem = """{"type":"about:blank","title":"","status":401,"code":"auth.token.invalid"}"""
            respond(
                problem,
                HttpStatusCode.Unauthorized,
                headersOf(HttpHeaders.ContentType, "application/problem+json"),
            )
        }
    }

    private class FakeTokens(var stored: String?, private val onRefresh: () -> String?) : SessionTokens {
        val rejected = mutableListOf<String?>()

        override suspend fun accessToken(): String? = stored

        override suspend fun refresh(rejected: String?): String? {
            this.rejected += rejected
            return onRefresh().also { stored = it }
        }
    }

    private fun client(valid: String, tokens: SessionTokens) =
        signedInServerClient(server(valid), ServerAddress("http://localhost:8080"), tokens).http

    @Test
    fun requestsCarryTheAccessToken() = runTest {
        val tokens = FakeTokens("good") { error("not needed") }

        val answer = client("good", tokens).get("/v1/profile").bodyAsText()

        assertEquals("http://localhost:8080/v1/profile", answer)
        assertEquals(listOf<String?>("Bearer good"), sentTokens)
    }

    @Test
    fun aRefusedTokenIsRefreshedAndTheRequestSentAgain() = runTest {
        val tokens = FakeTokens("old") { "new" }

        client("new", tokens).get("/v1/profile")

        assertEquals(listOf<String?>("Bearer old", "Bearer new"), sentTokens)
        assertEquals(listOf<String?>("old"), tokens.rejected)
    }

    @Test
    fun requestsRefusedTogetherShareOneRefresh() = runTest {
        val tokens = FakeTokens("old") { "new" }
        val client = client("new", tokens)

        List(3) { async { client.get("/v1/profile") } }.awaitAll()

        assertEquals(1, tokens.rejected.size)
    }

    @Test
    fun aSessionThatIsOverFailsWithTheServersCode() = runTest {
        val tokens = FakeTokens("old") { null }
        val client = client("new", tokens)

        assertEquals(Outcome.Failure(AppError("auth.token.invalid")), networkCall { client.get("/v1/profile") })
    }

    @Test
    fun aServerThatStopsAnsweringWhileRefreshingIsServerUnavailable() = runTest {
        val tokens = FakeTokens("old") { throw IOException("Connection refused") }
        val client = client("new", tokens)

        assertEquals(
            Outcome.Failure(AppError(CommonErrorCodes.SERVER_UNAVAILABLE)),
            networkCall {
                client.get("/v1/profile")
            },
        )
    }

    @Test
    fun theTokenNeverGoesToAnotherHost() = runTest {
        val tokens = FakeTokens("good") { "good" }
        val client = client("good", tokens)

        networkCall { client.get("https://example.test/rates") }

        assertEquals(listOf<String?>(null), sentTokens)
    }
}
