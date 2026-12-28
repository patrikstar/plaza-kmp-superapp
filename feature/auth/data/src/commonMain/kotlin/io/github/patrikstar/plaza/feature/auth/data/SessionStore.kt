package io.github.patrikstar.plaza.feature.auth.data

import androidx.datastore.core.DataStore
import io.github.patrikstar.plaza.core.common.outcome.AppErrorException
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.SessionTokens
import io.github.patrikstar.plaza.core.network.networkCall
import io.github.patrikstar.plaza.feature.auth.api.ResidenceSource
import io.github.patrikstar.plaza.feature.auth.api.Session
import io.github.patrikstar.plaza.feature.auth.api.SignedInUserSource
import io.github.patrikstar.plaza.feature.auth.contract.AuthApiErrorCodes
import io.github.patrikstar.plaza.feature.auth.contract.RefreshRequest
import io.github.patrikstar.plaza.feature.auth.contract.SessionResponse
import io.github.patrikstar.plaza.shared.kernel.Country
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * The session on the device, and its tokens for every request to the server. Two requests that both need a refresh are
 * no problem: Ktor runs one refresh at a time, and the second finds the new token here.
 */
internal class SessionStore(
    private val file: DataStore<StoredSession>,
    private val server: AuthServer,
) : SessionTokens, CurrentUser, SignedInUserSource, ResidenceSource {

    /** In memory only: a demo doesn't outlive the process. */
    private val demo = MutableStateFlow<Session?>(null)

    val isDemo: Boolean get() = demo.value != null

    val session: Flow<Session?> =
        combine(file.data, demo) { stored, demo -> demo ?: stored.toSession() }.distinctUntilChanged()

    override val id: Flow<String?> = session.map { it?.userId }.distinctUntilChanged()

    override val name: Flow<String?> = session.map { it?.name }.distinctUntilChanged()

    override val country: Flow<Country?> =
        combine(file.data, demo) { stored, demo -> if (demo != null) DEMO_COUNTRY else Country.of(stored.countryCode) }
            .distinctUntilChanged()

    suspend fun dataOwnerId(): String = file.data.first().dataOwnerId

    fun startDemo() {
        demo.value = Session(userId = "demo", name = "Olena Koval", email = "olena@plaza.example", isDemo = true)
    }

    suspend fun start(session: SessionResponse) {
        file.updateData { StoredSession.of(session.user, session.tokens) }
    }

    suspend fun updateUser(userId: String, name: String, email: String, country: Country?) {
        // Signed out, or in as someone else, while the request was on its way: nothing to update.
        file.updateData { if (it.userId == userId) it.withUser(name, email, country?.code.orEmpty()) else it }
    }

    suspend fun signOut() {
        demo.value = null
        file.updateData { StoredSession.SignedOut }
    }

    /** The data on the device keeps its owner. */
    suspend fun end() {
        demo.value = null
        file.updateData { it.ended() }
    }

    override suspend fun accessToken(): String? = file.data.first().accessToken.ifEmpty { null }

    /** Empty while signed out. */
    suspend fun refreshToken(): String = file.data.first().refreshToken

    override suspend fun refresh(rejected: String?): String? {
        val stored = file.data.first()
        if (stored.accessToken != rejected) return stored.accessToken.ifEmpty { null }
        if (stored.refreshToken.isEmpty()) return null

        val updated = when (val result = networkCall { server.refresh(RefreshRequest(stored.refreshToken)) }) {
            is Outcome.Success -> stored.replaceWith { withTokens(result.value) }
            is Outcome.Failure -> {
                val error = result.error
                if (error.code !in sessionOverCodes) throw error.cause ?: AppErrorException(error)
                stored.replaceWith { ended() }
            }
        }
        return updated.accessToken.ifEmpty { null }
    }

    /** Only if it is still the stored one: the user may have signed out meanwhile. */
    private suspend fun StoredSession.replaceWith(change: StoredSession.() -> StoredSession): StoredSession =
        file.updateData { current -> if (current.refreshToken == refreshToken) current.change() else current }

    private companion object {
        val DEMO_COUNTRY = Country.UA

        val sessionOverCodes = setOf(
            AuthApiErrorCodes.SESSION_EXPIRED,
            AuthApiErrorCodes.SESSION_REVOKED,
            AuthApiErrorCodes.TOKEN_INVALID,
        )
    }
}
