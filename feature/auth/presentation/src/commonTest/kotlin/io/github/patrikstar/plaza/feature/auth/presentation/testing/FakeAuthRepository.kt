package io.github.patrikstar.plaza.feature.auth.presentation.testing

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.auth.api.Session
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.domain.ChallengeId
import io.github.patrikstar.plaza.feature.auth.domain.CodeChallenge
import io.github.patrikstar.plaza.feature.auth.domain.NewAccount
import io.github.patrikstar.plaza.shared.kernel.Country
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A fake, not a mock: the test sets the answers and reads the calls. */
internal class FakeAuthRepository : AuthRepository {

    private val mutableSession = MutableStateFlow<Session?>(null)
    override val session: StateFlow<Session?> = mutableSession.asStateFlow()

    fun startSession(session: Session) {
        mutableSession.value = session
    }

    val signInCalls = mutableListOf<Pair<String, String>>()

    /** The next `signIn` answers. */
    var signInResult: Outcome<ChallengeId> = Outcome.Success(ChallengeId("challenge-1"))

    override suspend fun signIn(email: String, password: String): Outcome<ChallengeId> {
        signInCalls += email to password
        return signInResult
    }

    val signUpCalls = mutableListOf<NewAccount>()
    var signUpResult: Outcome<ChallengeId> = Outcome.Success(ChallengeId("challenge-1"))

    override suspend fun signUp(account: NewAccount): Outcome<ChallengeId> {
        signUpCalls += account
        return signUpResult
    }

    val challenge = MutableStateFlow<CodeChallenge?>(
        CodeChallenge(ChallengeId("challenge-1"), "demo@plaza.dev", codeLength = 6, resendAvailableIn = 30.seconds),
    )

    override fun observeChallenge(id: ChallengeId): Flow<CodeChallenge?> = challenge

    val verifiedCodes = mutableListOf<String>()

    /** While set, `verifyCode` fails with it. */
    var verifyError: AppError? = null

    override suspend fun verifyCode(id: ChallengeId, code: String): Outcome<Unit> {
        verifiedCodes += code
        verifyError?.let { return Outcome.Failure(it) }
        // Like the real backend: an accepted code uses the challenge up, before the call returns.
        challenge.value = null
        mutableSession.value = Session("user-1", "Demo User", "demo@plaza.dev")
        return Outcome.Success(Unit)
    }

    var resendCount = 0

    /** While set, `resendCode` fails with it. */
    var resendError: AppError? = null

    override suspend fun resendCode(id: ChallengeId): Outcome<Unit> {
        resendCount++
        resendError?.let { return Outcome.Failure(it) }
        // A bit less than the first one: a StateFlow keeps an equal value to itself.
        challenge.value = challenge.value?.copy(resendAvailableIn = 30.seconds - resendCount.milliseconds)
        return Outcome.Success(Unit)
    }

    val resetEmails = mutableListOf<String>()
    var resetRequestResult: Outcome<ChallengeId> = Outcome.Success(ChallengeId("challenge-1"))

    override suspend fun requestPasswordReset(email: String): Outcome<ChallengeId> {
        resetEmails += email
        return resetRequestResult
    }

    val verifiedResetCodes = mutableListOf<String>()

    override suspend fun verifyResetCode(id: ChallengeId, code: String): Outcome<Unit> {
        verifiedResetCodes += code
        verifyError?.let { return Outcome.Failure(it) }
        challenge.value = null
        return Outcome.Success(Unit)
    }

    val newPasswords = mutableListOf<Pair<ChallengeId, String>>()

    /** While set, `resetPassword` fails with it. */
    var resetError: AppError? = null

    override suspend fun resetPassword(id: ChallengeId, newPassword: String): Outcome<Unit> {
        newPasswords += id to newPassword
        resetError?.let { return Outcome.Failure(it) }
        mutableSession.value = Session("user-1", "Demo User", "demo@plaza.dev")
        return Outcome.Success(Unit)
    }

    val passwordChanges = mutableListOf<Pair<String, String>>()

    /** While set, `changePassword` fails with it. */
    var changePasswordError: AppError? = null

    override suspend fun changePassword(current: String, new: String): Outcome<Unit> {
        passwordChanges += current to new
        return changePasswordError?.let { Outcome.Failure(it) } ?: Outcome.Success(Unit)
    }

    override suspend fun updateUser(userId: String, name: String, email: String, country: Country?) = Unit

    override suspend fun signOut() {
        mutableSession.value = null
    }

    override suspend fun endSession() {
        mutableSession.value = null
    }

    var hasWaitingData = false
    var demosStarted = 0
    var demoError: AppError? = null

    override suspend fun hasWaitingData(): Boolean = hasWaitingData

    override suspend fun startDemo(): Outcome<Unit> {
        demoError?.let { return Outcome.Failure(it) }
        demosStarted++
        return Outcome.Success(Unit)
    }
}
