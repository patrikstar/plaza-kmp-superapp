package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.feature.auth.contract.ChallengeResponse
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.ProblemDetails
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.application.install
import io.ktor.server.testing.ApplicationTestBuilder
import java.net.URI
import java.time.Clock
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.serializer
import org.koin.dsl.module
import org.koin.ktor.plugin.Koin
import org.testcontainers.containers.GenericContainer
import org.testcontainers.postgresql.PostgreSQLContainer

internal suspend inline fun <reified T> ApplicationTestBuilder.post(path: String, body: Any): T {
    val response = postJson(path, body)
    assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
    return Json.decodeFromString(response.bodyAsText())
}

internal suspend fun ApplicationTestBuilder.postJson(path: String, body: Any, token: String? = null): HttpResponse =
    client.post(path) {
        token?.let { bearerAuth(it) }
        contentType(ContentType.Application.Json)
        setBody(encodeBody(body))
    }

internal fun encodeBody(body: Any): String = Json.encodeToString(serializer(body.javaClass), body)

internal fun verify(challenge: ChallengeResponse) = "/v1/auth/challenges/${challenge.challengeId}/verify"

internal suspend fun assertProblem(response: HttpResponse, status: HttpStatusCode, code: String) {
    val problem = Json.decodeFromString<ProblemDetails>(response.bodyAsText())
    assertEquals(status, response.status)
    assertEquals(code, problem.code)
    assertNotNull(problem.traceId)
}

/** The code of every field the server refused. */
internal suspend fun HttpResponse.fieldErrors(): Map<String, String> {
    val problem = Json.decodeFromString<ProblemDetails>(bodyAsText())
    assertEquals(HttpStatusCode.UnprocessableEntity, status)
    assertEquals(ApiErrorCodes.VALIDATION_FAILED, problem.code)
    return problem.fieldErrors.associate { it.field to it.code }
}

internal fun withMailpit(test: (GenericContainer<*>) -> Unit) {
    GenericContainer(MAILPIT_IMAGE).withExposedPorts(SMTP_PORT, MAILPIT_API_PORT).use { mailpit ->
        mailpit.start()
        test(mailpit)
    }
}

/** The code from the newest email's subject, `123456 is your Plaza code`. */
internal fun GenericContainer<*>.lastCode(): String {
    val message = URI("http://$host:${getMappedPort(MAILPIT_API_PORT)}/api/v1/message/latest").toURL().readText()
    val subject = Json.parseToJsonElement(message).jsonObject.getValue("Subject").jsonPrimitive.content
    return subject.substringBefore(' ')
}

internal fun withPostgres(test: (PostgreSQLContainer) -> Unit) {
    PostgreSQLContainer(POSTGRES_IMAGE).use { postgres ->
        postgres.start()
        test(postgres)
    }
}

internal fun ApplicationTestBuilder.serverOn(
    postgres: PostgreSQLContainer,
    mailpit: GenericContainer<*>? = null,
    ratesUrl: String? = null,
    clock: Clock = Clock.systemUTC(),
    settings: Map<String, String> = emptyMap(),
) {
    val config = ServerConfig.from(
        buildMap {
            put("PLAZA_DB_URL", postgres.jdbcUrl)
            put("PLAZA_DB_USER", postgres.username)
            put("PLAZA_DB_PASSWORD", postgres.password)
            // Parcels hurry.
            put("PLAZA_DELIVERY_STEP_SECONDS", "1")
            // Nobody takes a seat a test has chosen.
            put("PLAZA_TICKETS_STEP_SECONDS", "3600")
            putAll(settings)
            if (ratesUrl != null) put("PLAZA_RATES_URL", ratesUrl)
            if (mailpit != null) {
                put("PLAZA_SMTP_HOST", mailpit.host)
                put("PLAZA_SMTP_PORT", mailpit.getMappedPort(SMTP_PORT).toString())
            }
        },
    )
    application {
        install(Koin) {
            modules(
                serverModule,
                module {
                    single<ServerConfig> { config }
                    single<Clock> { clock }
                },
            )
        }
        configureServer()
    }
}

// The same versions as in `compose.yaml`.
private const val POSTGRES_IMAGE = "postgres:18.7-alpine"
private const val MAILPIT_IMAGE = "axllent/mailpit:v1.35.1"
private const val SMTP_PORT = 1025
private const val MAILPIT_API_PORT = 8025
