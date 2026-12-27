package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.ProblemDetails
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.json.Json

/** @property path `v1`, `accounts`, … */
internal class DemoRequest(
    val method: HttpMethod,
    val path: List<String>,
    val query: Parameters,
    val body: ByteArray,
) {
    fun <T> read(type: DeserializationStrategy<T>): T = DemoJson.decodeFromString(type, body.decodeToString())
}

internal class DemoAnswer private constructor(val status: HttpStatusCode, val type: ContentType, val body: ByteArray) {
    companion object {
        val done = json(HttpStatusCode.NoContent, "")
        val notFound = problem(HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)

        fun <T> ok(type: SerializationStrategy<T>, value: T) =
            json(HttpStatusCode.OK, DemoJson.encodeToString(type, value))

        fun picture(type: ContentType, file: ByteArray) = DemoAnswer(HttpStatusCode.OK, type, file)

        fun problem(status: HttpStatusCode, code: String): DemoAnswer {
            val problem = ProblemDetails(type = "about:blank", title = "Demo", status = status.value, code = code)
            val body = DemoJson.encodeToString(ProblemDetails.serializer(), problem)
            return DemoAnswer(status, ContentType.Application.ProblemJson, body.encodeToByteArray())
        }

        private fun json(status: HttpStatusCode, body: String) =
            DemoAnswer(status, ContentType.Application.Json, body.encodeToByteArray())
    }
}

internal fun conflict(code: String) = DemoAnswer.problem(HttpStatusCode.Conflict, code)

private val DemoJson = Json { ignoreUnknownKeys = true }
