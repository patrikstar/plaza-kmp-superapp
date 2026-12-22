package io.github.patrikstar.plaza.feature.kyc.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.retryingForever
import io.github.patrikstar.plaza.feature.kyc.api.IdentityStatus
import io.github.patrikstar.plaza.feature.kyc.api.IdentityStatusSource
import io.github.patrikstar.plaza.feature.kyc.domain.ApplicationStatus
import io.github.patrikstar.plaza.feature.kyc.domain.IdentityApplication
import io.github.patrikstar.plaza.feature.kyc.domain.KycRepository
import io.github.patrikstar.plaza.feature.kyc.domain.PersonDetails
import io.github.patrikstar.plaza.feature.kyc.domain.PhotoKind
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet

/** The application is in memory only: personal data doesn't lie on the device (ADR-037). */
internal class ServerKycRepository(
    private val server: KycServer,
    private val currentUser: CurrentUser,
) : KycRepository, IdentityStatusSource {

    /** [request]: the number of the request it is the answer to. */
    private class Known(val userId: String, val request: Long, val application: IdentityApplication)

    private val known = MutableStateFlow<Known?>(null)
    private val requests = MutableStateFlow(0L)

    /** Follows the signed-in user's application. Never returns. */
    suspend fun run() {
        currentUser.id.collectLatest { userId ->
            known.update { current -> current?.takeIf { it.userId == userId } }
            if (userId != null) follow()
        }
    }

    private suspend fun follow(): Nothing = retryingForever { works ->
        // A request first: it renews an expired token, and works where WebSockets are blocked.
        refresh().getOrThrow()
        server.listen {
            works()
            refresh().getOrThrow()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeApplication(): Flow<IdentityApplication> = currentUser.id.flatMapLatest { userId ->
        flow {
            if (userId == null) return@flow
            if (known.value?.userId != userId) refresh().getOrThrow()
            emitAll(applicationOf(userId))
        }
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    override val status: Flow<IdentityStatus> = currentUser.id
        .flatMapLatest { userId -> applicationOf(userId) }
        .map { application ->
            when (application.status) {
                ApplicationStatus.Draft, ApplicationStatus.Rejected -> IdentityStatus.Unconfirmed
                ApplicationStatus.InReview -> IdentityStatus.InReview
                ApplicationStatus.Approved -> IdentityStatus.Confirmed
            }
        }
        .distinctUntilChanged()

    override suspend fun saveDraft(details: PersonDetails): Outcome<Unit> =
        server.saveDraft(details.toDto()).thenShown()

    override suspend fun savePhoto(kind: PhotoKind, jpeg: ByteArray): Outcome<Unit> =
        server.savePhoto(kind.toDto(), jpeg).thenShown()

    override suspend fun submit(): Outcome<Unit> = server.submit().thenShown()

    private fun applicationOf(userId: String?): Flow<IdentityApplication> =
        known.mapNotNull { current -> current?.takeIf { it.userId == userId }?.application }

    /** When only this fails the change is still made: it comes with the next signal or connection. */
    private suspend fun Outcome<Unit>.thenShown(): Outcome<Unit> = onSuccess { refresh() }

    private suspend fun refresh(): Outcome<Unit> = outcomeOf {
        val userId = currentUser.id.first() ?: return@outcomeOf
        val request = requests.updateAndGet { it + 1 }
        val application = server.application().getOrThrow().toDomain()
        // Signed out meanwhile: nothing of theirs stays.
        if (currentUser.id.first() != userId) return@outcomeOf
        known.update { current ->
            // An answer that was overtaken by a later one is outdated.
            val isOutdated = current != null && current.userId == userId && current.request > request
            if (isOutdated) current else Known(userId, request, application)
        }
    }
}
