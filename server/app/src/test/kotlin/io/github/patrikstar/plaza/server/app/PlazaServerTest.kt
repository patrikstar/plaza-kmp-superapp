package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.feature.auth.contract.AuthApiErrorCodes
import io.github.patrikstar.plaza.feature.auth.contract.ChallengeResponse
import io.github.patrikstar.plaza.feature.auth.contract.DeleteAccountRequest
import io.github.patrikstar.plaza.feature.auth.contract.ProfileResponse
import io.github.patrikstar.plaza.feature.auth.contract.RefreshRequest
import io.github.patrikstar.plaza.feature.auth.contract.SessionResponse
import io.github.patrikstar.plaza.feature.auth.contract.SignUpRequest
import io.github.patrikstar.plaza.feature.auth.contract.TokensResponse
import io.github.patrikstar.plaza.feature.auth.contract.VerifyCodeRequest
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.ProblemDetails
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.application.install
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import java.net.URI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.serializer
import org.koin.dsl.module
import org.koin.ktor.plugin.Koin
import org.testcontainers.containers.GenericContainer
import org.testcontainers.postgresql.PostgreSQLContainer

/** The real server on a real PostgreSQL and a real mail server. Needs Docker. */
class PlazaServerTest {

    @Test
    fun theServerStartsOnAnEmptyDatabase() = withPostgres { postgres ->
        testApplication {
            serverOn(postgres)

            assertEquals(HttpStatusCode.OK, client.get("/health").status)
        }
    }

    @Test
    fun aDatabaseLostAfterTheStartIsReported() = withPostgres { postgres ->
        testApplication {
            serverOn(postgres)
            client.get("/health")

            postgres.stop()

            assertEquals(HttpStatusCode.ServiceUnavailable, client.get("/health").status)
        }
    }

    @Test
    fun anAccountLivesFromRegistrationToDeletion() = withPostgres { postgres ->
        withMailpit { mailpit ->
            testApplication {
                serverOn(postgres, mailpit)

                val challenge = post<ChallengeResponse>(
                    "/v1/auth/sign-up",
                    SignUpRequest("Олена", "olena@example.com", "correct horse"),
                )
                val code = mailpit.lastCode()
                val wrongCode = if (code == "000000") "000001" else "000000"
                val refused = postJson(verify(challenge), VerifyCodeRequest(wrongCode, "Pixel"))
                assertProblem(refused, HttpStatusCode.BadRequest, AuthApiErrorCodes.OTP_INVALID)

                val session = post<SessionResponse>(verify(challenge), VerifyCodeRequest(code, "Pixel"))
                val tokens = post<TokensResponse>("/v1/auth/refresh", RefreshRequest(session.tokens.refreshToken))

                val profile = client.get("/v1/profile") { bearerAuth(tokens.accessToken) }
                assertEquals(session.profile, Json.decodeFromString<ProfileResponse>(profile.bodyAsText()))
                assertEquals("Олена", session.profile.name)

                val deleted = postJson("/v1/profile/delete", DeleteAccountRequest("correct horse"), tokens.accessToken)
                assertEquals(HttpStatusCode.NoContent, deleted.status)
                val refresh = postJson("/v1/auth/refresh", RefreshRequest(tokens.refreshToken))
                assertProblem(refresh, HttpStatusCode.Unauthorized, AuthApiErrorCodes.SESSION_REVOKED)
            }
        }
    }

    @Test
    fun codesGuessedAtOnceAreAllCounted() = withPostgres { postgres ->
        withMailpit { mailpit ->
            testApplication {
                serverOn(postgres, mailpit)
                val challenge = post<ChallengeResponse>(
                    "/v1/auth/sign-up",
                    SignUpRequest("Olena", "olena@example.com", "correct horse"),
                )
                val wrongCode = if (mailpit.lastCode() == "000000") "000001" else "000000"

                val statuses = coroutineScope {
                    List(20) { async { postJson(verify(challenge), VerifyCodeRequest(wrongCode, "Pixel")).status } }
                        .awaitAll()
                }

                assertEquals(4, statuses.count { it == HttpStatusCode.BadRequest })
                assertEquals(16, statuses.count { it == HttpStatusCode.TooManyRequests })
            }
        }
    }

    @Test
    fun everyFailureIsProblemDetails() = withPostgres { postgres ->
        testApplication {
            serverOn(postgres)

            assertProblem(client.get("/nowhere"), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)
            assertProblem(client.get("/v1/profile"), HttpStatusCode.Unauthorized, AuthApiErrorCodes.TOKEN_INVALID)
            val brokenJson = client.post("/v1/auth/sign-in") {
                contentType(ContentType.Application.Json)
                setBody("{")
            }
            assertProblem(brokenJson, HttpStatusCode.BadRequest, ApiErrorCodes.REQUEST_MALFORMED)
            val unknownChallenge = client.post("/v1/auth/challenges/none/resend")
            assertProblem(unknownChallenge, HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)
        }
    }

    private suspend inline fun <reified T> ApplicationTestBuilder.post(path: String, body: Any): T {
        val response = postJson(path, body)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return Json.decodeFromString(response.bodyAsText())
    }

    private suspend fun ApplicationTestBuilder.postJson(path: String, body: Any, token: String? = null): HttpResponse =
        client.post(path) {
            token?.let { bearerAuth(it) }
            contentType(ContentType.Application.Json)
            setBody(Json.encodeToString(serializer(body.javaClass), body))
        }

    private fun verify(challenge: ChallengeResponse) = "/v1/auth/challenges/${challenge.challengeId}/verify"

    private suspend fun assertProblem(response: HttpResponse, status: HttpStatusCode, code: String) {
        val problem = Json.decodeFromString<ProblemDetails>(response.bodyAsText())
        assertEquals(status, response.status)
        assertEquals(code, problem.code)
        assertNotNull(problem.traceId)
    }

    private fun withMailpit(test: (GenericContainer<*>) -> Unit) {
        GenericContainer(MAILPIT_IMAGE).withExposedPorts(SMTP_PORT, MAILPIT_API_PORT).use { mailpit ->
            mailpit.start()
            test(mailpit)
        }
    }

    /** The code from the newest email's subject, `123456 is your Plaza code`. */
    private fun GenericContainer<*>.lastCode(): String {
        val message = URI("http://$host:${getMappedPort(MAILPIT_API_PORT)}/api/v1/message/latest").toURL().readText()
        val subject = Json.parseToJsonElement(message).jsonObject.getValue("Subject").jsonPrimitive.content
        return subject.substringBefore(' ')
    }

    private fun withPostgres(test: (PostgreSQLContainer) -> Unit) {
        PostgreSQLContainer(POSTGRES_IMAGE).use { postgres ->
            postgres.start()
            test(postgres)
        }
    }

    private fun ApplicationTestBuilder.serverOn(postgres: PostgreSQLContainer, mailpit: GenericContainer<*>? = null) {
        val config = ServerConfig.from(
            buildMap {
                put("PLAZA_DB_URL", postgres.jdbcUrl)
                put("PLAZA_DB_USER", postgres.username)
                put("PLAZA_DB_PASSWORD", postgres.password)
                if (mailpit != null) {
                    put("PLAZA_SMTP_HOST", mailpit.host)
                    put("PLAZA_SMTP_PORT", mailpit.getMappedPort(SMTP_PORT).toString())
                }
            },
        )
        application {
            install(Koin) { modules(serverModule, module { single<ServerConfig> { config } }) }
            configureServer()
        }
    }

    private companion object {
        // The same versions as in `compose.yaml`.
        const val POSTGRES_IMAGE = "postgres:18.7-alpine"
        const val MAILPIT_IMAGE = "axllent/mailpit:v1.35.1"
        const val SMTP_PORT = 1025
        const val MAILPIT_API_PORT = 8025
    }
}
