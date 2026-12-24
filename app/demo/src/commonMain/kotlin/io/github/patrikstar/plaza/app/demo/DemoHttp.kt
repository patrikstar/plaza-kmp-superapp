package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.ProblemDetails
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
    private val body: String,
) {
    fun <T> read(type: DeserializationStrategy<T>): T = DemoJson.decodeFromString(type, body)
}

internal class DemoAnswer private constructor(val status: HttpStatusCode, val body: String) {
    companion object {
        val done = DemoAnswer(HttpStatusCode.NoContent, "")
        val notFound = problem(HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)

        fun <T> ok(type: SerializationStrategy<T>, value: T) =
            DemoAnswer(HttpStatusCode.OK, DemoJson.encodeToString(type, value))

        fun problem(status: HttpStatusCode, code: String): DemoAnswer {
            val problem = ProblemDetails(type = "about:blank", title = "Demo", status = status.value, code = code)
            return DemoAnswer(status, DemoJson.encodeToString(ProblemDetails.serializer(), problem))
        }
    }
}

private val DemoJson = Json { ignoreUnknownKeys = true }
