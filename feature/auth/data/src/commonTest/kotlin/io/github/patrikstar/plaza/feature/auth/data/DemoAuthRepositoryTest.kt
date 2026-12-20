package io.github.patrikstar.plaza.feature.auth.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.auth.data.DemoAuthRepository.Companion.CODE_LIFETIME
import io.github.patrikstar.plaza.feature.auth.data.DemoAuthRepository.Companion.DEMO_ACCOUNT
import io.github.patrikstar.plaza.feature.auth.data.DemoAuthRepository.Companion.MAX_FAILED_ATTEMPTS
import io.github.patrikstar.plaza.feature.auth.data.DemoAuthRepository.Companion.RESEND_COOLDOWN
import io.github.patrikstar.plaza.feature.auth.domain.AuthErrorCodes
import io.github.patrikstar.plaza.feature.auth.domain.ChallengeId
import io.github.patrikstar.plaza.feature.auth.domain.CodeChallenge
import io.github.patrikstar.plaza.feature.auth.domain.Session
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class DemoAuthRepositoryTest {

    private val time = TestTimeSource()
    private val repository = DemoAuthRepository(
        sessionStore = InMemoryDataStore(StoredSession.SignedOut),
        timeSource = time,
        random = Random(seed = 42),
    )

    private suspend fun signInToDemo(): ChallengeId =
        (repository.signIn(DEMO_ACCOUNT.email, DEMO_ACCOUNT.password) as Outcome.Success).value

    private suspend fun challenge(id: ChallengeId): CodeChallenge? = repository.observeChallenge(id).first()

    private suspend fun codeOf(id: ChallengeId): String = requireNotNull(challenge(id)?.demoCode)

    private fun failure(code: String) = Outcome.Failure(AppError(code))

    @Test
    fun demoAccountOpensChallengeWithSixDigitCode() = runTest {
        val id = signInToDemo()

        val challenge = requireNotNull(challenge(id))
        assertEquals(DEMO_ACCOUNT.email, challenge.email)
        assertEquals(RESEND_COOLDOWN, challenge.resendAvailableIn)
        assertEquals(6, challenge.codeLength)
        assertEquals(true, challenge.demoCode?.matches(Regex("\\d{6}")))
        assertNull(repository.session.first())
    }

    @Test
    fun emailIsMatchedIgnoringCaseAndSpaces() = runTest {
        val outcome = repository.signIn("  Demo@Plaza.DEV ", DEMO_ACCOUNT.password)

        assertIs<Outcome.Success<ChallengeId>>(outcome)
    }

    @Test
    fun wrongEmailOrPasswordIsTheSameError() = runTest {
        val invalid = failure(AuthErrorCodes.CREDENTIALS_INVALID)

        assertEquals(invalid, repository.signIn("other@plaza.dev", DEMO_ACCOUNT.password))
        assertEquals(invalid, repository.signIn(DEMO_ACCOUNT.email, "wrong"))
    }

    @Test
    fun rightCodeStartsSessionAndUsesUpChallenge() = runTest {
        val id = signInToDemo()

        val outcome = repository.verifyCode(id, codeOf(id))

        assertEquals(Outcome.Success(Unit), outcome)
        assertEquals(Session(DEMO_ACCOUNT.email), repository.session.first())
        assertNull(challenge(id))
        assertEquals(failure(CommonErrorCodes.NOT_FOUND), repository.verifyCode(id, "000000"))
    }

    @Test
    fun signOutEndsSession() = runTest {
        val id = signInToDemo()
        repository.verifyCode(id, codeOf(id))

        repository.signOut()

        assertNull(repository.session.first())
    }

    @Test
    fun wrongCodeIsRejectedAndChallengeLocksAfterTooManyAttempts() = runTest {
        val id = signInToDemo()
        val wrongCode = if (codeOf(id) == "000000") "111111" else "000000"

        repeat(MAX_FAILED_ATTEMPTS - 1) {
            assertEquals(failure(AuthErrorCodes.OTP_INVALID), repository.verifyCode(id, wrongCode))
        }
        assertEquals(failure(AuthErrorCodes.OTP_TOO_MANY_ATTEMPTS), repository.verifyCode(id, wrongCode))

        assertEquals(failure(AuthErrorCodes.OTP_TOO_MANY_ATTEMPTS), repository.verifyCode(id, codeOf(id)))
        assertEquals(failure(AuthErrorCodes.OTP_TOO_MANY_ATTEMPTS), repository.resendCode(id))
        assertNull(repository.session.first())
    }

    @Test
    fun codeExpires() = runTest {
        val id = signInToDemo()
        time += CODE_LIFETIME

        assertEquals(failure(AuthErrorCodes.OTP_EXPIRED), repository.verifyCode(id, codeOf(id)))
    }

    @Test
    fun resendWaitsForCooldownThenReplacesCode() = runTest {
        val id = signInToDemo()
        val firstCode = codeOf(id)

        assertEquals(failure(AuthErrorCodes.OTP_RESEND_TOO_SOON), repository.resendCode(id))

        time += RESEND_COOLDOWN - 10.seconds
        assertEquals(10.seconds, challenge(id)?.resendAvailableIn)

        time += 10.seconds
        assertEquals(Duration.ZERO, challenge(id)?.resendAvailableIn)
        assertEquals(Outcome.Success(Unit), repository.resendCode(id))

        val secondCode = codeOf(id)
        assertNotEquals(firstCode, secondCode)
        assertEquals(RESEND_COOLDOWN, challenge(id)?.resendAvailableIn)
        assertEquals(failure(AuthErrorCodes.OTP_INVALID), repository.verifyCode(id, firstCode))
        assertEquals(Outcome.Success(Unit), repository.verifyCode(id, secondCode))
    }

    @Test
    fun resendAfterExpiryGivesWorkingCode() = runTest {
        val id = signInToDemo()
        time += CODE_LIFETIME

        repository.resendCode(id)

        assertEquals(Outcome.Success(Unit), repository.verifyCode(id, codeOf(id)))
    }

    @Test
    fun unknownChallengeIsNotFound() = runTest {
        val unknown = ChallengeId("unknown")

        assertNull(challenge(unknown))
        assertEquals(failure(CommonErrorCodes.NOT_FOUND), repository.verifyCode(unknown, "123456"))
        assertEquals(failure(CommonErrorCodes.NOT_FOUND), repository.resendCode(unknown))
    }
}
