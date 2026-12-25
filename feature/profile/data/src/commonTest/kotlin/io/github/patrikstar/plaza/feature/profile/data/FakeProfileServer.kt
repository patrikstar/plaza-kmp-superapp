package io.github.patrikstar.plaza.feature.profile.data

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.io.IOException

/** Answers like the real one (`server/auth`), as far as the app can tell: exact JSON, statuses and codes. */
internal class FakeProfileServer {
    /** `PATCH /v1/profile {"country":…}`, in order. */
    val requests = mutableListOf<String>()

    var userId = "user-1"
    var country = "UA"
    var isDown = false

    val engine = MockEngine { request ->
        if (isDown) throw IOException("Connection refused")
        val path = request.url.encodedPath
        val body = request.body.toByteArray().decodeToString()
        requests += "${request.method.value} $path $body".trim()
        when {
            path == "/v1/profile" -> {
                COUNTRY.find(body)?.let { country = it.groupValues[1] }
                respond(profile(), headers = headersOf(HttpHeaders.ContentType, "application/json"))
            }
            path != "/v1/profile/delete" -> problem(HttpStatusCode.NotFound, "common.resource.not_found")
            PASSWORD !in body -> problem(HttpStatusCode.Forbidden, "auth.credentials.invalid")
            else -> respond("", HttpStatusCode.NoContent)
        }
    }

    private fun profile() = """{"id":"$userId","name":"Demo User","email":"demo@plaza.dev",""" +
        """"country":"$country","editable":["country","phone"]}"""

    private fun MockRequestHandleScope.problem(status: HttpStatusCode, code: String) = respond(
        """{"type":"about:blank","title":"","status":${status.value},"code":"$code"}""",
        status,
        headersOf(HttpHeaders.ContentType, "application/problem+json"),
    )

    companion object {
        const val PASSWORD = "plaza-demo"
        private val COUNTRY = Regex("\"country\":\"(..)\"")
    }
}
