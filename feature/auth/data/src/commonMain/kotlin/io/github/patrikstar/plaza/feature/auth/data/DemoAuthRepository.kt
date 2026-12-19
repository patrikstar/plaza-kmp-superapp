package io.github.patrikstar.plaza.feature.auth.data

import androidx.datastore.core.DataStore
import io.github.patrikstar.plaza.core.common.error.CodedError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.common.state.updateAndReturn
import io.github.patrikstar.plaza.feature.auth.domain.AuthErrorCodes
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.domain.ChallengeId
import io.github.patrikstar.plaza.feature.auth.domain.CodeChallenge
import io.github.patrikstar.plaza.feature.auth.domain.DemoAccount
import io.github.patrikstar.plaza.feature.auth.domain.Session
import kotlin.random.Random
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Stands in for the auth server until it exists (ADR-021). Knows one account, [DEMO_ACCOUNT], and plays the server's
 * rules for one-time codes, so the screens meet every error they will meet with the server: wrong code, expired
 * code, locked challenge, resend too soon. The code is not emailed but returned as [CodeChallenge.demoCode].
 *
 * The session is real: it is kept in [sessionStore] on the device (ADR-028), so a restart stays signed in. Pending
 * challenges are not: after a restart a code can't be verified, as with the server (it forgets them too).
 *
 * Lock-free: challenges and their id counter are one immutable [State] in a `MutableStateFlow`, changed with
 * compare-and-set. A change is a pure function of the state and may run again if another write gets in first, so
 * new codes are drawn from [random] before it; if it throws, nothing is written.
 */
internal class DemoAuthRepository(
    private val sessionStore: DataStore<StoredSession>,
    private val timeSource: TimeSource.WithComparableMarks = TimeSource.Monotonic,
    private val random: Random = Random.Default,
) : AuthRepository {

    override val session: Flow<Session?> = sessionStore.data.map { it.toSession() }.distinctUntilChanged()

    override val demoAccount: DemoAccount = DEMO_ACCOUNT

    private val state = MutableStateFlow(State(challenges = emptyMap(), lastChallengeNumber = 0L))

    override suspend fun signIn(email: String, password: String): Outcome<ChallengeId> = outcomeOf {
        val isDemoAccount = email.trim().equals(DEMO_ACCOUNT.email, ignoreCase = true) &&
            password == DEMO_ACCOUNT.password
        if (!isDemoAccount) throw AuthException(AuthErrorCodes.CREDENTIALS_INVALID)
        val challenge = newChallenge(DEMO_ACCOUNT.email)
        state.updateAndReturn { current ->
            val number = current.lastChallengeNumber + 1
            val id = ChallengeId("challenge-$number")
            State(challenges = current.challenges + (id to challenge), lastChallengeNumber = number) to id
        }
    }

    override fun observeChallenge(id: ChallengeId): Flow<CodeChallenge?> =
        state.map { it.challenges[id]?.toCodeChallenge(id) }.distinctUntilChanged()

    override suspend fun verifyCode(id: ChallengeId, code: String): Outcome<Unit> = outcomeOf {
        // A wrong code is a failure that still writes (one more failed attempt), so the lambda returns the error
        // instead of throwing it: a throw would discard the write.
        val (email, wrongCodeError) = state.updateAndReturn { current ->
            val challenge = current.pending(id)
            when {
                challenge.isLocked -> throw AuthException(AuthErrorCodes.OTP_TOO_MANY_ATTEMPTS)
                challenge.issuedAt.elapsedNow() >= CODE_LIFETIME -> throw AuthException(AuthErrorCodes.OTP_EXPIRED)
                code != challenge.code -> {
                    val failed = challenge.copy(failedAttempts = challenge.failedAttempts + 1)
                    val error =
                        if (failed.isLocked) AuthErrorCodes.OTP_TOO_MANY_ATTEMPTS else AuthErrorCodes.OTP_INVALID
                    current.withChallenges(current.challenges + (id to failed)) to (challenge.email to error)
                }
                else -> current.withChallenges(current.challenges - id) to (challenge.email to null)
            }
        }
        if (wrongCodeError != null) throw AuthException(wrongCodeError)
        sessionStore.updateData { Session(email).toStored() }
    }

    override suspend fun resendCode(id: ChallengeId): Outcome<Unit> = outcomeOf {
        // The new code is drawn outside the update, whose lambda must stay pure; checking first means a refused
        // resend draws nothing. The update checks again: the challenge may have changed in between.
        val renewed = newChallenge(state.value.pending(id).requireResendable().email)
        state.update { current ->
            current.pending(id).requireResendable()
            current.withChallenges(current.challenges + (id to renewed))
        }
    }

    override suspend fun signOut() {
        sessionStore.updateData { StoredSession.SignedOut }
    }

    private fun PendingChallenge.requireResendable(): PendingChallenge = apply {
        when {
            isLocked -> throw AuthException(AuthErrorCodes.OTP_TOO_MANY_ATTEMPTS)
            issuedAt.elapsedNow() < RESEND_COOLDOWN -> throw AuthException(AuthErrorCodes.OTP_RESEND_TOO_SOON)
        }
    }

    private fun State.pending(id: ChallengeId): PendingChallenge =
        challenges[id] ?: throw AuthException(CommonErrorCodes.NOT_FOUND)

    private fun newChallenge(email: String) = PendingChallenge(
        email = email,
        code = random.nextInt(until = CODE_BOUND).toString().padStart(CODE_LENGTH, '0'),
        issuedAt = timeSource.markNow(),
    )

    private fun PendingChallenge.toCodeChallenge(id: ChallengeId) = CodeChallenge(
        id = id,
        email = email,
        codeLength = CODE_LENGTH,
        resendAvailableIn = (RESEND_COOLDOWN - issuedAt.elapsedNow()).coerceAtLeast(Duration.ZERO),
        demoCode = code,
    )

    /** Everything but the session, which is on the device. [lastChallengeNumber] lives here, not in a `var`, so a retried write can't skip ids. */
    private data class State(
        val challenges: Map<ChallengeId, PendingChallenge>,
        val lastChallengeNumber: Long,
    ) {
        fun withChallenges(changed: Map<ChallengeId, PendingChallenge>) = copy(challenges = changed)
    }

    private data class PendingChallenge(
        val email: String,
        val code: String,
        val issuedAt: ComparableTimeMark,
        val failedAttempts: Int = 0,
    ) {
        val isLocked: Boolean get() = failedAttempts >= MAX_FAILED_ATTEMPTS
    }

    private class AuthException(override val code: String) :
        Exception(code),
        CodedError

    companion object {
        val DEMO_ACCOUNT = DemoAccount(email = "demo@plaza.dev", password = "plaza-demo")
        const val CODE_LENGTH = 6
        private const val CODE_BOUND = 1_000_000
        val CODE_LIFETIME = 5.minutes
        val RESEND_COOLDOWN = 30.seconds
        const val MAX_FAILED_ATTEMPTS = 5
    }
}
