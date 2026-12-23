package io.github.patrikstar.plaza.feature.auth.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import kotlinx.coroutines.flow.Flow

/**
 * Registration and sign-in, both in two steps (ADR-021): the form opens a [CodeChallenge], the one-time code from the
 * email starts a [Session]. Failures carry the codes of [AuthErrorCodes].
 */
public interface AuthRepository {
    /**
     * The session kept on the device (ADR-028); `null` while signed out. It works offline, and becomes `null` by itself
     * when the server ends the session. The first value comes once the device's storage is read: the app waits for it
     * to choose its first screen.
     */
    public val session: Flow<Session?>

    /**
     * The account exists once the code is accepted. A taken email looks like any other here; its owner gets an email that
     * says so instead of a code.
     */
    public suspend fun signUp(account: NewAccount): Outcome<ChallengeId>

    /** Wrong email or password is one error, [AuthErrorCodes.CREDENTIALS_INVALID]: it never tells which one. */
    public suspend fun signIn(email: String, password: String): Outcome<ChallengeId>

    /** `null` once the challenge is gone: used, or unknown (the app restarted). */
    public fun observeChallenge(id: ChallengeId): Flow<CodeChallenge?>

    /** Starts the [session]. The data of another user, or of nobody known, is erased first ([LocalUserData]). */
    public suspend fun verifyCode(id: ChallengeId, code: String): Outcome<Unit>

    /** A new code replaces the old one; allowed after [CodeChallenge.resendAvailableIn]. */
    public suspend fun resendCode(id: ChallengeId): Outcome<Unit>

    /**
     * Opens a challenge for a forgotten password (ADR-043): [verifyResetCode], then [resetPassword] with the same id. An
     * unknown email looks like any other here; its owner gets an email that says so instead of a code.
     */
    public suspend fun requestPasswordReset(email: String): Outcome<ChallengeId>

    /** Allows one [resetPassword], for a few minutes. Uses the challenge up, but signs nobody in yet. */
    public suspend fun verifyResetCode(id: ChallengeId, code: String): Outcome<Unit>

    /**
     * Starts the [session] with the new password, like [verifyCode]; every other session of the account ends. Too late, or
     * after a restart of the app, it is [AuthErrorCodes.PASSWORD_RESET_EXPIRED].
     */
    public suspend fun resetPassword(id: ChallengeId, newPassword: String): Outcome<Unit>

    /** Asks the server who the user is, and so whether the session is still good there. Offline it only fails. */
    public suspend fun refreshProfile(): Outcome<Unit>

    /**
     * Whether the data of someone whose session the server ended is waiting on the device for them to sign in again.
     * [startDemo] would erase it.
     */
    public suspend fun hasWaitingData(): Boolean

    /**
     * Starts a [Session.isDemo] session with made-up data and no server (ADR-040). Erases what is on the device first;
     * [signOut] ends it and erases everything again. It isn't kept: after a restart nobody is signed in.
     */
    public suspend fun startDemo(): Outcome<Unit>

    /**
     * Deletes the account on the server for good, then does what [signOut] does. A wrong password is
     * [AuthErrorCodes.CREDENTIALS_INVALID]; after any failure the account and the session are still there.
     */
    public suspend fun deleteAccount(password: String): Outcome<Unit>

    /**
     * Ends the [session] and erases [LocalUserData]. The server isn't told: the session expires there by itself
     * (ADR-033).
     */
    public suspend fun signOut()

    /**
     * Ends the [session] like the server does: the data stays on the device for the same person. For a session that ends
     * without the person asking to be forgotten here, e.g. after a long time without activity (ADR-042).
     */
    public suspend fun endSession()
}
