package io.github.patrikstar.plaza.feature.auth.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import kotlinx.coroutines.flow.Flow

/**
 * Sign-in in two steps (ADR-021): email and password open a [CodeChallenge], the one-time code from it starts a
 * [Session]. Failures carry the codes of [AuthErrorCodes].
 */
public interface AuthRepository {
    /**
     * The session kept on the device (ADR-028); `null` while signed out. The first value comes once the device's
     * storage is read: the app waits for it to choose its first screen.
     */
    public val session: Flow<Session?>

    /** A shared account anyone can try the app with; only the local fake backend has one. */
    public val demoAccount: DemoAccount?

    /** Wrong email or password is one error, [AuthErrorCodes.CREDENTIALS_INVALID]: it never tells which one. */
    public suspend fun signIn(email: String, password: String): Outcome<ChallengeId>

    /** `null` once the challenge is gone: used, or unknown (the app restarted). */
    public fun observeChallenge(id: ChallengeId): Flow<CodeChallenge?>

    public suspend fun verifyCode(id: ChallengeId, code: String): Outcome<Unit>

    /** A new code replaces the old one; allowed after [CodeChallenge.resendAvailableIn]. */
    public suspend fun resendCode(id: ChallengeId): Outcome<Unit>

    /**
     * Ends the [session]. Never fails: the device forgets the session even if the server can't be told (it will
     * expire there).
     */
    public suspend fun signOut()
}
