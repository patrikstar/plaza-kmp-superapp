package io.github.patrikstar.plaza.feature.auth.data

import io.github.patrikstar.plaza.core.common.error.CodedError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Stands in for the auth server until it exists (ADR-021). Knows one account, [DEMO_ACCOUNT], and plays the server's
 * rules for one-time codes, so the screens meet every error they will meet with the server: wrong code, expired
 * code, locked challenge, resend too soon. The code is not emailed but returned as [CodeChallenge.demoCode].
 */
internal class InMemoryAuthRepository(
    private val timeSource: TimeSource.WithComparableMarks = TimeSource.Monotonic,
    private val random: Random = Random.Default,
) : AuthRepository {

    private val mutableSession = MutableStateFlow<Session?>(null)

    override val session: StateFlow<Session?> = mutableSession.asStateFlow()

    override val demoAccount: DemoAccount = DEMO_ACCOUNT

    private val challenges = MutableStateFlow<Map<ChallengeId, PendingChallenge>>(emptyMap())

    // Writes read, change and publish the whole map: without the lock two concurrent writes would lose one.
    private val writeLock = Mutex()

    private var lastChallengeNumber = 0L

    override suspend fun signIn(email: String, password: String): Outcome<ChallengeId> = write {
        val isDemoAccount = email.trim().equals(DEMO_ACCOUNT.email, ignoreCase = true) &&
            password == DEMO_ACCOUNT.password
        if (!isDemoAccount) throw AuthException(AuthErrorCodes.CREDENTIALS_INVALID)
        val id = ChallengeId("challenge-${++lastChallengeNumber}")
        challenges.update { it + (id to newChallenge(DEMO_ACCOUNT.email)) }
        id
    }

    override fun observeChallenge(id: ChallengeId): Flow<CodeChallenge?> =
        challenges.map { all -> all[id]?.toCodeChallenge(id) }.distinctUntilChanged()

    override suspend fun verifyCode(id: ChallengeId, code: String): Outcome<Unit> = write {
        val challenge = pending(id)
        when {
            challenge.isLocked -> throw AuthException(AuthErrorCodes.OTP_TOO_MANY_ATTEMPTS)
            challenge.issuedAt.elapsedNow() >= CODE_LIFETIME -> throw AuthException(AuthErrorCodes.OTP_EXPIRED)
            code != challenge.code -> {
                val failed = challenge.copy(failedAttempts = challenge.failedAttempts + 1)
                challenges.update { it + (id to failed) }
                val error = if (failed.isLocked) AuthErrorCodes.OTP_TOO_MANY_ATTEMPTS else AuthErrorCodes.OTP_INVALID
                throw AuthException(error)
            }
        }
        challenges.update { it - id }
        mutableSession.value = Session(challenge.email)
    }

    override suspend fun resendCode(id: ChallengeId): Outcome<Unit> = write {
        val challenge = pending(id)
        when {
            challenge.isLocked -> throw AuthException(AuthErrorCodes.OTP_TOO_MANY_ATTEMPTS)
            challenge.issuedAt.elapsedNow() < RESEND_COOLDOWN -> throw AuthException(AuthErrorCodes.OTP_RESEND_TOO_SOON)
        }
        challenges.update { it + (id to newChallenge(challenge.email)) }
    }

    private suspend fun <T> write(block: () -> T): Outcome<T> = writeLock.withLock { outcomeOf(block) }

    private fun pending(id: ChallengeId): PendingChallenge =
        challenges.value[id] ?: throw AuthException(CommonErrorCodes.NOT_FOUND)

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
