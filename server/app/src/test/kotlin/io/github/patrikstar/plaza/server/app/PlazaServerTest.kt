package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.feature.auth.contract.AuthApiErrorCodes
import io.github.patrikstar.plaza.feature.auth.contract.ChallengeResponse
import io.github.patrikstar.plaza.feature.auth.contract.ChangePasswordRequest
import io.github.patrikstar.plaza.feature.auth.contract.NewPasswordRequest
import io.github.patrikstar.plaza.feature.auth.contract.PasswordResetRequest
import io.github.patrikstar.plaza.feature.auth.contract.RefreshRequest
import io.github.patrikstar.plaza.feature.auth.contract.ResetPermissionResponse
import io.github.patrikstar.plaza.feature.auth.contract.SessionResponse
import io.github.patrikstar.plaza.feature.auth.contract.SignInRequest
import io.github.patrikstar.plaza.feature.auth.contract.TokensResponse
import io.github.patrikstar.plaza.feature.auth.contract.VerifyCodeRequest
import io.github.patrikstar.plaza.feature.auth.contract.VerifyResetCodeRequest
import io.github.patrikstar.plaza.feature.profile.contract.DeleteProfileRequest
import io.github.patrikstar.plaza.feature.profile.contract.ProfileResponse
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json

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
                    signUpRequest("Олена", "olena@example.com"),
                )
                val code = mailpit.lastCode()
                val wrongCode = if (code == "000000") "000001" else "000000"
                val refused = postJson(verify(challenge), VerifyCodeRequest(wrongCode, "Pixel"))
                assertProblem(refused, HttpStatusCode.BadRequest, AuthApiErrorCodes.OTP_INVALID)

                val session = post<SessionResponse>(verify(challenge), VerifyCodeRequest(code, "Pixel"))
                val tokens = post<TokensResponse>("/v1/auth/refresh", RefreshRequest(session.tokens.refreshToken))

                val profile = client.get("/v1/profile") { bearerAuth(tokens.accessToken) }
                val user = Json.decodeFromString<ProfileResponse>(profile.bodyAsText())
                assertEquals(
                    listOf(user.id, user.name, user.email, user.country),
                    listOf(session.user.id, session.user.name, session.user.email, session.user.country),
                )
                assertEquals("Олена Koval", session.user.name)

                val deleted = postJson("/v1/profile/delete", DeleteProfileRequest("correct horse"), tokens.accessToken)
                assertEquals(HttpStatusCode.NoContent, deleted.status)
                val refresh = postJson("/v1/auth/refresh", RefreshRequest(tokens.refreshToken))
                assertProblem(refresh, HttpStatusCode.Unauthorized, AuthApiErrorCodes.SESSION_REVOKED)
            }
        }
    }

    @Test
    fun aForgottenPasswordIsReplacedOnceEvenByTwoRequestsAtOnce() = withPostgres { postgres ->
        withMailpit { mailpit ->
            testApplication {
                serverOn(postgres, mailpit)
                val signUp = post<ChallengeResponse>("/v1/auth/sign-up", signUpRequest("Olena", "olena@example.com"))
                val old = post<SessionResponse>(verify(signUp), VerifyCodeRequest(mailpit.lastCode(), "Pixel"))

                val reset =
                    post<ChallengeResponse>("/v1/auth/password-reset", PasswordResetRequest("olena@example.com"))
                val permission = post<ResetPermissionResponse>(
                    "/v1/auth/password-reset/${reset.challengeId}/verify",
                    VerifyResetCodeRequest(mailpit.lastCode()),
                )
                val answers = coroutineScope {
                    List(2) { attempt ->
                        async {
                            val request = NewPasswordRequest(permission.resetToken, "new password $attempt", "Pixel")
                            postJson("/v1/auth/password-reset/complete", request)
                        }
                    }.awaitAll()
                }

                val accepted = answers.single { it.status == HttpStatusCode.OK }
                assertProblem(
                    answers.single { it != accepted },
                    HttpStatusCode.BadRequest,
                    AuthApiErrorCodes.PASSWORD_RESET_EXPIRED,
                )
                val session = Json.decodeFromString<SessionResponse>(accepted.bodyAsText())
                assertEquals(old.user.id, session.user.id)
                post<TokensResponse>("/v1/auth/refresh", RefreshRequest(session.tokens.refreshToken))
                val refresh = postJson("/v1/auth/refresh", RefreshRequest(old.tokens.refreshToken))
                assertProblem(refresh, HttpStatusCode.Unauthorized, AuthApiErrorCodes.SESSION_REVOKED)

                val newPassword = "new password ${answers.indexOf(accepted)}"
                post<ChallengeResponse>("/v1/auth/sign-in", SignInRequest("olena@example.com", newPassword))
            }
        }
    }

    /** Each device would end the other's session. */
    @Test
    fun aPasswordChangedOnTwoDevicesAtOnceIsChangedByOne() = withPostgres { postgres ->
        withMailpit { mailpit ->
            testApplication {
                serverOn(postgres, mailpit)
                val signUp = post<ChallengeResponse>("/v1/auth/sign-up", signUpRequest("Olena", "olena@example.com"))
                val phone = post<SessionResponse>(verify(signUp), VerifyCodeRequest(mailpit.lastCode(), "Pixel"))
                val signIn =
                    post<ChallengeResponse>("/v1/auth/sign-in", SignInRequest("olena@example.com", "correct horse"))
                val tablet = post<SessionResponse>(verify(signIn), VerifyCodeRequest(mailpit.lastCode(), "Tablet"))
                val devices = listOf(phone.tokens, tablet.tokens)

                val answers = coroutineScope {
                    devices.mapIndexed { device, tokens ->
                        async {
                            val request =
                                ChangePasswordRequest("correct horse", "new password $device", tokens.refreshToken)
                            postJson("/v1/auth/password", request, tokens.accessToken)
                        }
                    }.awaitAll()
                }

                val winner = answers.indexOfFirst { it.status == HttpStatusCode.NoContent }
                assertProblem(answers[1 - winner], HttpStatusCode.Forbidden, AuthApiErrorCodes.CREDENTIALS_INVALID)
                post<TokensResponse>("/v1/auth/refresh", RefreshRequest(devices[winner].refreshToken))
                val refresh = postJson("/v1/auth/refresh", RefreshRequest(devices[1 - winner].refreshToken))
                assertProblem(refresh, HttpStatusCode.Unauthorized, AuthApiErrorCodes.SESSION_REVOKED)
                post<ChallengeResponse>("/v1/auth/sign-in", SignInRequest("olena@example.com", "new password $winner"))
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
                    signUpRequest("Olena", "olena@example.com"),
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
}
