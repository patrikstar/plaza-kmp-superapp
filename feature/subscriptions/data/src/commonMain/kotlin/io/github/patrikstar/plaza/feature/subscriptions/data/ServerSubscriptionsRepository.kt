package io.github.patrikstar.plaza.feature.subscriptions.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.retryingForever
import io.github.patrikstar.plaza.feature.subscriptions.database.SubscriptionsDao
import io.github.patrikstar.plaza.feature.subscriptions.domain.Subscription
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionDraft
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionId
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionService
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.TimeZone

/**
 * Room has everything the server has, and [run] keeps it so (ADR-052). A change goes to the server first.
 *
 * @param timeZone read on every call: it changes when the user travels.
 */
internal class ServerSubscriptionsRepository(
    private val server: SubscriptionsServer,
    private val dao: SubscriptionsDao,
    private val transactions: DatabaseTransactions,
    private val currentUser: CurrentUser,
    private val today: Today,
    private val timeZone: () -> TimeZone,
) : SubscriptionsRepository {

    /** One at a time, or an older answer could replace a newer one. */
    private val refreshing = Mutex()

    /** Follows the signed-in user's subscriptions. Never returns. */
    suspend fun run(): Nothing = retryingForever { works ->
        // A request first: it renews an expired token, and works where WebSockets are blocked.
        refresh().getOrThrow()
        refreshServices().getOrThrow()
        server.listen {
            works()
            refresh().getOrThrow()
        }
    }

    override fun observeSubscriptions(): Flow<List<Subscription>> = flow {
        val isKnown = dao.subscriptions().isNotEmpty()
        if (!isKnown) refresh().getOrThrow()
        // What is known shows at once, and the server's answer replaces it.
        emitAll(merge(observeKnown(), flow { if (isKnown) refresh() }))
    }

    /**
     * Compared only after the dates are counted: a refresh that brings nothing new on the next day still moves them, and it
     * comes whenever the app is back.
     */
    override fun observeKnown(): Flow<List<Subscription>> =
        combine(dao.observeSubscriptions(), dao.observeServices()) { subscriptions, services ->
            val servicesById = services.associate { it.id to it.toDomain() }
            val day = today()
            subscriptions
                .mapNotNull { it.toDomain(servicesById[it.serviceId], day) }
                .sortedWith(compareBy({ it.nextOn }, { it.name.lowercase() }, { it.id.value }))
        }.distinctUntilChanged()

    override fun observeServices(): Flow<List<SubscriptionService>> = flow {
        if (dao.services().isEmpty()) refreshServices().getOrThrow()
        emitAll(dao.observeServices())
    }.distinctUntilChanged().map { services -> services.map { it.toDomain() } }

    /** When only the refresh fails the change is still made, and the server's signal brings it later. */
    override suspend fun save(id: SubscriptionId, draft: SubscriptionDraft): Outcome<Unit> =
        server.save(id.value, draft.toApi(timeZone())).onSuccess { refresh() }

    override suspend fun remove(id: SubscriptionId): Outcome<Unit> =
        server.delete(id.value).onSuccess { refresh() }

    private suspend fun refresh(): Outcome<Unit> = refreshing.withLock {
        outcomeOf {
            val userId = currentUser.id.first() ?: return@outcomeOf
            val subscriptions = server.subscriptions().getOrThrow().subscriptions.map { it.toEntity() }
            saveFor(userId) {
                dao.deleteSubscriptions()
                dao.saveSubscriptions(subscriptions)
            }
        }
    }

    private suspend fun refreshServices(): Outcome<Unit> = outcomeOf {
        val userId = currentUser.id.first() ?: return@outcomeOf
        val services = server.services().getOrThrow().services.map { it.toEntity() }
        saveFor(userId) {
            dao.deleteServices()
            dao.saveServices(services)
        }
    }

    /** Not after a sign-out: nothing of the user's session stays on the device (ADR-034). */
    private suspend fun saveFor(userId: String, save: suspend () -> Unit) = transactions.write {
        if (currentUser.id.first() == userId) save()
    }
}
