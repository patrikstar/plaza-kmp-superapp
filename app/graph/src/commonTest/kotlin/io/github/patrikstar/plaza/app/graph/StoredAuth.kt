package io.github.patrikstar.plaza.app.graph

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.domain.ChallengeId
import io.github.patrikstar.plaza.feature.auth.domain.CodeChallenge
import io.github.patrikstar.plaza.feature.auth.domain.NewAccount
import io.github.patrikstar.plaza.feature.auth.domain.Session
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

internal val DEMO_SESSION = Session("user-1", "Demo User", "demo@plaza.dev")

/** Only [session] and [refreshProfile] matter to the graph; the rest is never called. */
internal class StoredAuth(
    session: Session? = null,
    private val sessionFlow: Flow<Session?> = MutableStateFlow(session),
) : AuthRepository {
    var profileRefreshes = 0

    override val session: Flow<Session?> get() = sessionFlow

    override suspend fun signUp(account: NewAccount): Outcome<ChallengeId> = error("unused")

    override suspend fun signIn(email: String, password: String): Outcome<ChallengeId> = error("unused")

    override fun observeChallenge(id: ChallengeId): Flow<CodeChallenge?> = error("unused")

    override suspend fun verifyCode(id: ChallengeId, code: String): Outcome<Unit> = error("unused")

    override suspend fun resendCode(id: ChallengeId): Outcome<Unit> = error("unused")

    override suspend fun requestPasswordReset(email: String): Outcome<ChallengeId> = error("unused")

    override suspend fun verifyResetCode(id: ChallengeId, code: String): Outcome<Unit> = error("unused")

    override suspend fun resetPassword(id: ChallengeId, newPassword: String): Outcome<Unit> = error("unused")

    override suspend fun refreshProfile(): Outcome<Unit> {
        profileRefreshes++
        return Outcome.Success(Unit)
    }

    override suspend fun deleteAccount(password: String): Outcome<Unit> = error("unused")

    override suspend fun signOut(): Unit = error("unused")

    override suspend fun endSession() {
        (sessionFlow as MutableStateFlow).value = null
    }

    override suspend fun hasWaitingData(): Boolean = error("unused")

    override suspend fun startDemo(): Outcome<Unit> = error("unused")
}
