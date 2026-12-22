package io.github.patrikstar.plaza.core.network

import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.ktor.client.call.body
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.serialization.Serializable

class NetworkCallTest {

    @Serializable
    private data class Rate(val quote: String, val rate: Double)

    private fun client(handler: MockRequestHandler) = plazaHttpClient(MockEngine(handler))

    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    private suspend fun fetch(handler: MockRequestHandler): Outcome<Rate> {
        val client = client(handler)
        return networkCall { client.get("https://example.test/rate").body<Rate>() }
    }

    private fun Outcome<*>.code(): String? = (this as? Outcome.Failure)?.error?.code

    @Test
    fun successParsesJsonAndIgnoresUnknownFields() = runTest {
        val outcome = fetch { respond("""{"quote":"USD","rate":1.071,"date":"2026-12-19"}""", headers = jsonHeaders) }

        assertEquals(Outcome.Success(Rate("USD", 1.071)), outcome)
    }

    @Test
    fun serverErrorIsServerUnavailable() = runTest {
        val outcome = fetch { respond("oops", HttpStatusCode.ServiceUnavailable) }

        assertEquals(CommonErrorCodes.SERVER_UNAVAILABLE, outcome.code())
    }

    @Test
    fun notFoundAndRateLimitedKeepTheirMeaning() = runTest {
        assertEquals(CommonErrorCodes.NOT_FOUND, fetch { respond("", HttpStatusCode.NotFound) }.code())
        assertEquals(CommonErrorCodes.RATE_LIMITED, fetch { respond("", HttpStatusCode.TooManyRequests) }.code())
    }

    @Test
    fun otherClientErrorIsUnknown() = runTest {
        val outcome = fetch { respond("""{"status":422}""", HttpStatusCode.UnprocessableEntity, jsonHeaders) }

        assertEquals(CommonErrorCodes.UNKNOWN, outcome.code())
    }

    @Test
    fun ourServersErrorKeepsItsCode() = runTest {
        val problem = """{"type":"about:blank","title":"Wrong code","status":422,"code":"auth.otp.invalid"}"""
        val outcome = fetch {
            respond(
                problem,
                HttpStatusCode.UnprocessableEntity,
                headersOf(HttpHeaders.ContentType, "application/problem+json"),
            )
        }

        assertEquals("auth.otp.invalid", outcome.code())
    }

    @Test
    fun problemWithoutACodeFallsBackToTheStatus() = runTest {
        val outcome = fetch {
            respond(
                """{"title":"?"}""",
                HttpStatusCode.NotFound,
                headersOf(HttpHeaders.ContentType, "application/problem+json"),
            )
        }

        assertEquals(CommonErrorCodes.NOT_FOUND, outcome.code())
    }

    @Test
    fun unexpectedBodyIsMalformedResponse() = runTest {
        val outcome = fetch { respond("""{"quote":42}""", headers = jsonHeaders) }

        assertEquals(ClientErrorCodes.RESPONSE_MALFORMED, outcome.code())
    }

    @Test
    fun aServerThatDoesNotAnswerIsServerUnavailable() = runTest {
        val outcome = fetch { throw IOException("Connection refused") }

        assertEquals(CommonErrorCodes.SERVER_UNAVAILABLE, outcome.code())
    }

    @Test
    fun requestTimeoutIsTimeout() = runTest {
        val outcome = fetch { request -> throw HttpRequestTimeoutException(request.url.toString(), 20_000L) }

        assertEquals(ClientErrorCodes.TIMEOUT, outcome.code())
    }

    @Test
    fun cancellationIsNotAnError() = runTest {
        assertFailsWith<CancellationException> {
            networkCall<Unit> { throw CancellationException("screen closed") }
        }
    }
}
