package io.github.patrikstar.plaza.feature.auth.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.auth.api.Session
import io.github.patrikstar.plaza.feature.auth.contract.AuthApiErrorCodes
import io.github.patrikstar.plaza.feature.auth.contract.SignUpRules
import io.github.patrikstar.plaza.feature.auth.domain.AccountRules
import io.github.patrikstar.plaza.feature.auth.domain.AuthErrorCodes
import io.github.patrikstar.plaza.feature.auth.domain.ChallengeId
import io.github.patrikstar.plaza.feature.auth.domain.NewAccount
import io.github.patrikstar.plaza.shared.kernel.Country
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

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

        server.isDown = true
        assertEquals(failure(CommonErrorCodes.SERVER_UNAVAILABLE), repository.signIn("demo@plaza.dev", "plaza-demo"))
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
        server.isDown = true
        server.expireAccessToken()

        assertEquals(failure(CommonErrorCodes.SERVER_UNAVAILABLE), auth.askServer())

        assertEquals(demoSession, repository.session.first())
    }

    @Test
    fun anExpiredAccessTokenIsRefreshedAndBothTokensAreKept() = runTest {
        auth.signIn()

        repeat(2) {
            server.expireAccessToken()
            assertEquals(Outcome.Success(Unit), auth.askServer())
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

        auth.askServer()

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
        server.isDown = true
        val before = auth.erasedCount

        repository.signOut()

        assertNull(repository.session.first())
        assertNull(auth.store.accessToken())
        assertEquals(before + 1, auth.erasedCount)
        assertEquals("", auth.store.dataOwnerId())
    }

    /** ADR-042: the app lock ends a session nobody uses. */
    @Test
    fun endSessionKeepsTheDataForItsOwner() = runTest {
        auth.signIn()
        val owner = auth.store.dataOwnerId()
        val before = auth.erasedCount

        repository.endSession()

        assertNull(repository.session.first())
        assertNull(auth.store.accessToken())
        assertEquals(before, auth.erasedCount)
        assertEquals(owner, auth.store.dataOwnerId())
    }

    @Test
    fun signUpOpensAChallengeLikeSignIn() = runTest {
        val account = NewAccount(
            firstName = "Olena",
            lastName = "Koval",
            birthDate = LocalDate(1990, 12, 31),
            country = Country.UA,
            phone = "+380501234567",
            email = "olena@plaza.dev",
            password = "long enough",
        )

        assertEquals(Outcome.Success(id), repository.signUp(account))

        assertEquals(
            listOf(
                """POST /v1/auth/sign-up {"firstName":"Olena","lastName":"Koval","birthDate":"1990-12-31",""" +
                    """"country":"UA","phone":"+380501234567","email":"olena@plaza.dev","password":"long enough"}""",
            ),
            server.requests,
        )
        assertEquals("olena@plaza.dev", repository.observeChallenge(id).first()?.email)
    }

    @Test
    fun aForgottenPasswordTakesACodeThenANewPasswordAndSignsIn() = runTest {
        assertEquals(Outcome.Success(id), repository.requestPasswordReset("demo@plaza.dev"))
        assertEquals("demo@plaza.dev", repository.observeChallenge(id).first()?.email)

        assertEquals(Outcome.Success(Unit), repository.verifyResetCode(id, FakeServer.CODE))
        assertNull(repository.observeChallenge(id).first())
        assertNull(repository.session.first())

        assertEquals(Outcome.Success(Unit), repository.resetPassword(id, "battery staple"))
        assertEquals(demoSession, repository.session.first())
        assertEquals(
            listOf(
                """POST /v1/auth/password-reset {"email":"demo@plaza.dev"}""",
                """POST /v1/auth/password-reset/challenge-1/verify {"code":"123456"}""",
                """POST /v1/auth/password-reset/complete {"resetToken":"reset-1","newPassword":"battery staple",""" +
                    """"deviceName":"Test phone"}""",
            ),
            server.requests,
        )
    }

    @Test
    fun aNewPasswordNeedsARightCodeFirst() = runTest {
        repository.requestPasswordReset("demo@plaza.dev")
        assertEquals(failure(AuthErrorCodes.OTP_INVALID), repository.verifyResetCode(id, "000000"))

        assertEquals(failure(AuthErrorCodes.PASSWORD_RESET_EXPIRED), repository.resetPassword(id, "battery staple"))

        assertFalse(server.requests.any { "complete" in it })
    }

    @Test
    fun aFailedPasswordResetCanBeTriedAgain() = runTest {
        repository.requestPasswordReset("demo@plaza.dev")
        repository.verifyResetCode(id, FakeServer.CODE)
        server.isDown = true
        assertEquals(failure(CommonErrorCodes.SERVER_UNAVAILABLE), repository.resetPassword(id, "battery staple"))
        server.isDown = false
        server.canReset = false
        assertEquals(failure(AuthErrorCodes.PASSWORD_RESET_EXPIRED), repository.resetPassword(id, "battery staple"))
        assertNull(repository.session.first())

        server.canReset = true
        assertEquals(Outcome.Success(Unit), repository.resetPassword(id, "battery staple"))
    }

    /** "Forgot PIN?" leads here too (ADR-042): the person must find their data again. */
    @Test
    fun aPasswordResetKeepsTheDataOfTheSamePerson() = runTest {
        auth.signIn()
        repository.endSession()
        val before = auth.erasedCount

        repository.requestPasswordReset("demo@plaza.dev")
        repository.verifyResetCode(id, FakeServer.CODE)
        repository.resetPassword(id, "battery staple")

        assertEquals(demoSession, repository.session.first())
        assertEquals(before, auth.erasedCount)
    }

    @Test
    fun aChangedPasswordKeepsTheSessionAndTheData() = runTest {
        auth.signIn()
        val before = auth.erasedCount

        assertEquals(Outcome.Success(Unit), repository.changePassword("plaza-demo", "battery staple"))

        assertEquals(
            """POST /v1/auth/password {"currentPassword":"plaza-demo","newPassword":"battery staple",""" +
                """"refreshToken":"refresh-1"}""",
            server.requests.last(),
        )
        assertEquals(demoSession, repository.session.first())
        assertEquals("refresh-1", auth.store.refreshToken())
        assertEquals(before, auth.erasedCount)
    }

    @Test
    fun aWrongCurrentPasswordSignsNobodyOut() = runTest {
        auth.signIn()

        assertEquals(
            failure(AuthErrorCodes.CREDENTIALS_INVALID),
            repository.changePassword("guess", "battery staple"),
        )

        assertEquals(demoSession, repository.session.first())
    }

    @Test
    fun aPasswordIsChangedAlsoWithAnExpiredAccessToken() = runTest {
        auth.signIn()
        server.expireAccessToken()

        assertEquals(Outcome.Success(Unit), repository.changePassword("plaza-demo", "battery staple"))
    }

    @Test
    fun theServersNewsAboutTheUserReachEveryone() = runTest {
        auth.signIn()

        repository.updateUser("user-1", "New Name", "new@plaza.dev", Country.DE)

        assertEquals(Session("user-1", "New Name", "new@plaza.dev"), repository.session.first())
        assertEquals("New Name" to Country.DE, auth.store.name.first() to auth.store.country.first())
        assertEquals("access-1", auth.store.accessToken())
    }

    @Test
    fun newsAboutSomebodyElseChangeNothing() = runTest {
        auth.signIn()
        repository.updateUser("user-2", "New Name", "new@plaza.dev", Country.DE)
        assertEquals(demoSession, repository.session.first())

        repository.signOut()
        repository.updateUser("user-1", "New Name", "new@plaza.dev", Country.DE)
        assertNull(repository.session.first())
    }

    @Test
    fun accountRulesAreTheServers() {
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
        assertEquals(AuthApiErrorCodes.PASSWORD_RESET_EXPIRED, AuthErrorCodes.PASSWORD_RESET_EXPIRED)
    }

    private suspend fun aSessionEndedByTheServer() {
        auth.signIn()
        server.refreshToken = null
        server.expireAccessToken()
        auth.askServer()
        assertNull(repository.session.first())
    }

    @Test
    fun aDemoIsASessionWithoutTheServerAndIsNotKept() = runTest {
        val fixture = AuthFixture()

        assertEquals(Outcome.Success(Unit), fixture.repository.startDemo())

        assertEquals(listOf("restart", "fill"), fixture.demoSteps)
        assertEquals(1, fixture.erasedCount)
        assertEquals(true, fixture.repository.session.first()?.isDemo)
        assertEquals("Olena Koval", fixture.store.name.first())
        assertEquals("demo", fixture.client.http.get("/v1/profile").bodyAsText())
        assertEquals(emptyList(), fixture.server.requests)
        // A new process reads only the file.
        assertNull(AuthFixture(fixture.file).repository.session.first())

        fixture.repository.signOut()
        assertNull(fixture.repository.session.first())
        assertNull(fixture.store.name.first())
        assertEquals(2, fixture.erasedCount)
        assertFalse(fixture.repository.hasWaitingData())
    }

    @Test
    fun dataWaitsForItsOwnerAfterTheServerEndsTheSession() = runTest {
        val fixture = AuthFixture()
        assertFalse(fixture.repository.hasWaitingData())
        fixture.signIn()
        fixture.server.expireAccessToken()
        fixture.server.refreshToken = null
        fixture.askServer()

        assertNull(fixture.repository.session.first())
        assertTrue(fixture.repository.hasWaitingData())
    }
}
