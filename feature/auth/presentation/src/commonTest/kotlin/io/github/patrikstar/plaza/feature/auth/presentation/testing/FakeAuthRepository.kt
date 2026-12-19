package io.github.patrikstar.plaza.feature.auth.presentation.testing

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.domain.ChallengeId
import io.github.patrikstar.plaza.feature.auth.domain.CodeChallenge
import io.github.patrikstar.plaza.feature.auth.domain.DemoAccount
import io.github.patrikstar.plaza.feature.auth.domain.Session
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A fake, not a mock: the test sets the answers and reads the calls. */
internal class FakeAuthRepository(
    override val demoAccount: DemoAccount? = DemoAccount("demo@plaza.dev", "plaza-demo"),
) : AuthRepository {

    private val mutableSession = MutableStateFlow<Session?>(null)
    override val session: StateFlow<Session?> = mutableSession.asStateFlow()

    val signInCalls = mutableListOf<Pair<String, String>>()

    /** The next `signIn` answers. */
    var signInResult: Outcome<ChallengeId> = Outcome.Success(ChallengeId("challenge-1"))

    override suspend fun signIn(email: String, password: String): Outcome<ChallengeId> {
        signInCalls += email to password
        return signInResult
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
        mutableSession.value = Session("demo@plaza.dev")
        return Outcome.Success(Unit)
    }

    var resendCount = 0

    /** While set, `resendCode` fails with it. */
    var resendError: AppError? = null

    override suspend fun resendCode(id: ChallengeId): Outcome<Unit> {
        resendCount++
        resendError?.let { return Outcome.Failure(it) }
        challenge.value = challenge.value?.copy(resendAvailableIn = 30.seconds, demoCode = "new-$resendCount")
        return Outcome.Success(Unit)
    }

    override suspend fun signOut() {
        mutableSession.value = null
    }
}
