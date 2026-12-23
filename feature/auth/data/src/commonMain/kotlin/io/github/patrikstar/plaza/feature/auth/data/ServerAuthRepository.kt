package io.github.patrikstar.plaza.feature.auth.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.network.DemoServer
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.core.network.networkCall
import io.github.patrikstar.plaza.feature.auth.contract.ChallengeResponse
import io.github.patrikstar.plaza.feature.auth.contract.DeleteAccountRequest
import io.github.patrikstar.plaza.feature.auth.contract.NewPasswordRequest
import io.github.patrikstar.plaza.feature.auth.contract.PasswordResetRequest
import io.github.patrikstar.plaza.feature.auth.contract.ProfileApi
import io.github.patrikstar.plaza.feature.auth.contract.SessionResponse
import io.github.patrikstar.plaza.feature.auth.contract.SignInRequest
import io.github.patrikstar.plaza.feature.auth.contract.SignUpRequest
import io.github.patrikstar.plaza.feature.auth.contract.VerifyCodeRequest
import io.github.patrikstar.plaza.feature.auth.contract.VerifyResetCodeRequest
import io.github.patrikstar.plaza.feature.auth.domain.AuthErrorCodes
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.domain.ChallengeId
import io.github.patrikstar.plaza.feature.auth.domain.CodeChallenge
import io.github.patrikstar.plaza.feature.auth.domain.DemoData
import io.github.patrikstar.plaza.feature.auth.domain.LocalUserData
import io.github.patrikstar.plaza.feature.auth.domain.NewAccount
import io.github.patrikstar.plaza.feature.auth.domain.Session
import io.ktor.client.call.body
import io.ktor.client.plugins.resources.get
import io.ktor.client.plugins.resources.post
import io.ktor.client.request.setBody
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * Signs in through the server (ADR-033, ADR-034). The server owns the rules for codes; here is only what the code
 * screen shows about a challenge, in memory: after a restart the user signs in again.
 *
 * @param client for requests as the signed-in user; [server] is for becoming one.
 */
internal class ServerAuthRepository(
    private val server: AuthServer,
    private val client: ServerClient,
    private val store: SessionStore,
    private val localData: LocalUserData,
    private val demoServer: DemoServer,
    private val demoData: DemoData,
    private val deviceName: String,
    private val timeSource: TimeSource.WithComparableMarks = TimeSource.Monotonic,
) : AuthRepository {

    override val session: Flow<Session?> = store.session

    private val challenges = MutableStateFlow(emptyMap<ChallengeId, SentCode>())

    /** In memory, like [challenges]: by the challenge whose code was right. */
    private val resetTokens = MutableStateFlow(emptyMap<ChallengeId, String>())

    override suspend fun signUp(account: NewAccount): Outcome<ChallengeId> =
        openChallenge(account.email) { server.signUp(account.toRequest()) }

    override suspend fun signIn(email: String, password: String): Outcome<ChallengeId> =
        openChallenge(email) { server.signIn(SignInRequest(email, password)) }

    private suspend fun openChallenge(
        email: String,
        request: suspend () -> ChallengeResponse,
    ): Outcome<ChallengeId> = networkCall {
        val response = request()
        val id = ChallengeId(response.challengeId)
        val sentCode = response.toSentCode(email)
        challenges.update { it + (id to sentCode) }
        id
    }

    override fun observeChallenge(id: ChallengeId): Flow<CodeChallenge?> =
        // Distinct before the waiting time is worked out: a new code with the same wait must still reach the screen.
        challenges.map { it[id] }.distinctUntilChanged().map { it?.toCodeChallenge(id) }

    override suspend fun verifyCode(id: ChallengeId, code: String): Outcome<Unit> = networkCall {
        val response = server.verifyCode(id.value, VerifyCodeRequest(code, deviceName))
        // The code is used up: leaving the screen now must not lose the session it was good for.
        withContext(NonCancellable) { start(response) }
        challenges.update { it - id }
    }

    override suspend fun resendCode(id: ChallengeId): Outcome<Unit> = networkCall {
        val response = server.resendCode(id.value)
        challenges.update { all ->
            val old = all[id] ?: return@update all
            all + (id to response.toSentCode(old.email))
        }
    }

    override suspend fun requestPasswordReset(email: String): Outcome<ChallengeId> =
        openChallenge(email) { server.requestPasswordReset(PasswordResetRequest(email)) }

    override suspend fun verifyResetCode(id: ChallengeId, code: String): Outcome<Unit> = networkCall {
        val response = server.verifyResetCode(id.value, VerifyResetCodeRequest(code))
        resetTokens.update { it + (id to response.resetToken) }
        challenges.update { it - id }
    }

    override suspend fun resetPassword(id: ChallengeId, newPassword: String): Outcome<Unit> {
        val token = resetTokens.value[id]
            ?: return Outcome.Failure(AppError(AuthErrorCodes.PASSWORD_RESET_EXPIRED))
        return networkCall {
            val response = server.completePasswordReset(NewPasswordRequest(token, newPassword, deviceName))
            // The password is changed: leaving the screen now must not lose the session that came with it.
            withContext(NonCancellable) { start(response) }
            resetTokens.update { it - id }
        }
    }

    override suspend fun hasWaitingData(): Boolean = store.dataOwnerId().isNotEmpty()

    /** The session comes last: the main screen opens with everything in place. Not cancellable, like [signOut]. */
    override suspend fun startDemo(): Outcome<Unit> = withContext(NonCancellable) {
        outcomeOf {
            signOut()
            demoServer.restart()
            demoData.fill()
            store.startDemo()
        }
    }

    override suspend fun refreshProfile(): Outcome<Unit> = networkCall {
        // There is no profile on any server that could have changed.
        if (store.isDemo) return@networkCall
        store.updateProfile(client.http.get(ProfileApi()).body())
    }

    override suspend fun deleteAccount(password: String): Outcome<Unit> = networkCall {
        client.http.post(ProfileApi.Delete()) { setBody(DeleteAccountRequest(password)) }
        signOut()
    }

    /**
     * The session goes first: if erasing fails or the app is killed in between, the data has no owner and is erased
     * at the next sign-in. Not cancellable: the screen that asked is gone as soon as the session is.
     */
    override suspend fun signOut() {
        withContext(NonCancellable) {
            store.signOut()
            localData.erase()
        }
    }

    override suspend fun endSession() {
        withContext(NonCancellable) { store.end() }
    }

    private suspend fun start(session: SessionResponse) {
        if (store.dataOwnerId() != session.profile.id) localData.erase()
        store.start(session)
    }

    private fun ChallengeResponse.toSentCode(email: String) =
        SentCode(email, codeLength, resendAt = timeSource.markNow() + resendInSeconds.seconds)

    private data class SentCode(val email: String, val codeLength: Int, val resendAt: ComparableTimeMark) {
        fun toCodeChallenge(id: ChallengeId) = CodeChallenge(
            id = id,
            email = email,
            codeLength = codeLength,
            resendAvailableIn = (-resendAt.elapsedNow()).coerceAtLeast(Duration.ZERO),
        )
    }
}

private fun NewAccount.toRequest() = SignUpRequest(
    firstName = firstName,
    lastName = lastName,
    birthDate = birthDate.toString(),
    country = country.code,
    phone = phone,
    email = email,
    password = password,
)
