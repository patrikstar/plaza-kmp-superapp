package io.github.patrikstar.plaza.feature.auth.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.auth.contract.AuthApiErrorCodes
import io.github.patrikstar.plaza.feature.auth.contract.SignUpRules
import io.github.patrikstar.plaza.feature.auth.domain.AccountRules
import io.github.patrikstar.plaza.feature.auth.domain.AuthErrorCodes
import io.github.patrikstar.plaza.feature.auth.domain.ChallengeId
import io.github.patrikstar.plaza.feature.auth.domain.Session
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

class ServerAuthRepositoryTest {

    private val auth = AuthFixture()
    private val server = auth.server
    private val repository = auth.repository
    private val id = ChallengeId(FakeServer.CHALLENGE)
    private val demoSession = Session("user-1", "Demo User", "demo@plaza.dev")

    private fun failure(code: String) = Outcome.Failure(AppError(code))

    @Test
    fun signInSendsTheCredentialsAndOpensAChallenge() = runTest {
        assertEquals(Outcome.Success(id), repository.signIn("demo@plaza.dev", "plaza-demo"))

        assertEquals(
            listOf("""POST /v1/auth/sign-in {"email":"demo@plaza.dev","password":"plaza-demo"}"""),
            server.requests,
        )
        val challenge = repository.observeChallenge(id).first()!!
        assertEquals("demo@plaza.dev", challenge.email)
        assertEquals(6, challenge.codeLength)
        assertEquals(30.seconds, challenge.resendAvailableIn)
        assertNull(repository.session.first())
    }

    @Test
    fun errorsKeepTheServersCode() = runTest {
        assertEquals(failure(AuthErrorCodes.CREDENTIALS_INVALID), repository.signIn("demo@plaza.dev", "wrong"))
        repository.signIn("demo@plaza.dev", "plaza-demo")
        assertEquals(failure(AuthErrorCodes.OTP_INVALID), repository.verifyCode(id, "000000"))
        assertEquals(failure(CommonErrorCodes.NOT_FOUND), repository.verifyCode(ChallengeId("unknown"), "123456"))

        server.isOffline = true
        assertEquals(failure(ClientErrorCodes.NO_CONNECTION), repository.signIn("demo@plaza.dev", "plaza-demo"))
    }

    @Test
    fun theRightCodeStartsTheSessionAndUsesUpTheChallenge() = runTest {
        auth.signIn()

        assertEquals(demoSession, repository.session.first())
        assertNull(repository.observeChallenge(id).first())
        assertEquals(
            """POST /v1/auth/challenges/challenge-1/verify {"code":"123456","deviceName":"Test phone"}""",
            server.requests.last(),
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aNewCodeStartsTheWaitAgain() = runTest {
        repository.signIn("demo@plaza.dev", "plaza-demo")
        val waits = mutableListOf<Duration?>()
        repository.observeChallenge(id)
            .onEach { waits += it?.resendAvailableIn }
            .launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        auth.time += 40.seconds
        assertEquals(Duration.ZERO, repository.observeChallenge(id).first()?.resendAvailableIn)

        assertEquals(Outcome.Success(Unit), repository.resendCode(id))

        assertEquals(listOf<Duration?>(30.seconds, 30.seconds), waits)
    }

    @Test
    fun theSessionWorksOffline() = runTest {
        auth.signIn()
        server.isOffline = true
        server.expireAccessToken()

        assertEquals(failure(ClientErrorCodes.NO_CONNECTION), repository.refreshProfile())

        assertEquals(demoSession, repository.session.first())
    }

    @Test
    fun anExpiredAccessTokenIsRefreshedAndBothTokensAreKept() = runTest {
        auth.signIn()

        repeat(2) {
            server.expireAccessToken()
            assertEquals(Outcome.Success(Unit), repository.refreshProfile())
        }

        val stored = auth.file.data.first()
        assertEquals("access-3" to "refresh-3", stored.accessToken to stored.refreshToken)
    }

    @Test
    fun aSessionEndedByTheServerSignsOutButKeepsTheData() = runTest {
        auth.signIn()
        val erasedAtSignIn = auth.erasedCount
        server.refreshToken = null
        server.expireAccessToken()

        repository.refreshProfile()

        assertNull(repository.session.first())
        assertEquals(erasedAtSignIn, auth.erasedCount)
    }

    @Test
    fun theSameUserFindsTheirDataAfterTheServerEndedTheSession() = runTest {
        aSessionEndedByTheServer()
        val before = auth.erasedCount

        server.refreshToken = "refresh-9"
        auth.signIn()

        assertEquals(before, auth.erasedCount)
    }

    @Test
    fun anotherUserStartsWithoutThePreviousOnesData() = runTest {
        aSessionEndedByTheServer()
        val before = auth.erasedCount

        server.refreshToken = "refresh-9"
        server.userId = "user-2"
        auth.signIn()

        assertEquals(before + 1, auth.erasedCount)
        assertEquals("user-2", repository.session.first()?.userId)
    }

    @Test
    fun dataOfNobodyKnownIsErasedAtSignIn() = runTest {
        auth.signIn()

        assertEquals(1, auth.erasedCount)
    }

    @Test
    fun signOutForgetsTheSessionAndErasesTheDataWithoutTheServer() = runTest {
        auth.signIn()
        server.isOffline = true
        val before = auth.erasedCount

        repository.signOut()

        assertNull(repository.session.first())
        assertNull(auth.store.accessToken())
        assertEquals(before + 1, auth.erasedCount)
        assertEquals("", auth.store.dataOwnerId())
    }

    @Test
    fun signUpOpensAChallengeLikeSignIn() = runTest {
        assertEquals(Outcome.Success(id), repository.signUp("Olena", "olena@plaza.dev", "long enough"))

        assertEquals(
            listOf("""POST /v1/auth/sign-up {"name":"Olena","email":"olena@plaza.dev","password":"long enough"}"""),
            server.requests,
        )
        assertEquals("olena@plaza.dev", repository.observeChallenge(id).first()?.email)
    }

    @Test
    fun deletingTheAccountSignsOutAndErasesTheData() = runTest {
        auth.signIn()
        server.expireAccessToken()
        val before = auth.erasedCount

        assertEquals(Outcome.Success(Unit), repository.deleteAccount("plaza-demo"))

        assertEquals("""POST /v1/profile/delete {"password":"plaza-demo"}""", server.requests.last())
        assertNull(repository.session.first())
        assertEquals(before + 1, auth.erasedCount)
    }

    @Test
    fun aFailedDeletionKeepsEverything() = runTest {
        auth.signIn()
        val before = auth.erasedCount

        assertEquals(failure(AuthErrorCodes.CREDENTIALS_INVALID), repository.deleteAccount("wrong"))
        server.isOffline = true
        assertEquals(failure(ClientErrorCodes.NO_CONNECTION), repository.deleteAccount("plaza-demo"))

        assertEquals(demoSession, repository.session.first())
        assertEquals(before, auth.erasedCount)
    }

    @Test
    fun accountRulesAreTheServers() {
        assertEquals(SignUpRules.MAX_NAME_LENGTH, AccountRules.MAX_NAME_LENGTH)
        assertEquals(SignUpRules.MAX_EMAIL_LENGTH, AccountRules.MAX_EMAIL_LENGTH)
        assertEquals(SignUpRules.MIN_PASSWORD_LENGTH, AccountRules.MIN_PASSWORD_LENGTH)
        assertEquals(SignUpRules.MAX_PASSWORD_LENGTH, AccountRules.MAX_PASSWORD_LENGTH)
    }

    /** Presentation can't see the contract, so its codes are a copy (ADR-033). */
    @Test
    fun errorCodesAreTheServers() {
        assertEquals(AuthApiErrorCodes.CREDENTIALS_INVALID, AuthErrorCodes.CREDENTIALS_INVALID)
        assertEquals(AuthApiErrorCodes.OTP_INVALID, AuthErrorCodes.OTP_INVALID)
        assertEquals(AuthApiErrorCodes.OTP_EXPIRED, AuthErrorCodes.OTP_EXPIRED)
        assertEquals(AuthApiErrorCodes.OTP_TOO_MANY_ATTEMPTS, AuthErrorCodes.OTP_TOO_MANY_ATTEMPTS)
        assertEquals(AuthApiErrorCodes.OTP_RESEND_TOO_SOON, AuthErrorCodes.OTP_RESEND_TOO_SOON)
    }

    private suspend fun aSessionEndedByTheServer() {
        auth.signIn()
        server.refreshToken = null
        server.expireAccessToken()
        repository.refreshProfile()
        assertNull(repository.session.first())
    }
}
