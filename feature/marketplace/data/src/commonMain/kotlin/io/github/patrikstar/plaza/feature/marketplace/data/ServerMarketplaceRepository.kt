package io.github.patrikstar.plaza.feature.marketplace.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.flatMap
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.map
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.retryingForever
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingSummaryResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.PhotoSizes
import io.github.patrikstar.plaza.feature.marketplace.database.ListingEntity
import io.github.patrikstar.plaza.feature.marketplace.database.ListingEntity.Lists
import io.github.patrikstar.plaza.feature.marketplace.database.MarketplaceDao
import io.github.patrikstar.plaza.feature.marketplace.domain.DraftPhoto
import io.github.patrikstar.plaza.feature.marketplace.domain.Listing
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingDraft
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingId
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingPage
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingQuery
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingRules
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingSummary
import io.github.patrikstar.plaza.feature.marketplace.domain.Locker
import io.github.patrikstar.plaza.feature.marketplace.domain.LockerId
import io.github.patrikstar.plaza.feature.marketplace.domain.MarketplaceErrorCodes
import io.github.patrikstar.plaza.feature.marketplace.domain.MarketplaceRepository
import io.github.patrikstar.plaza.feature.marketplace.domain.Order
import io.github.patrikstar.plaza.feature.marketplace.domain.OrderId
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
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
 * Reads ask the server; Room has the last answers for when there is no connection (ADR-050). My listings and orders are
 * there completely, and [run] keeps them as the server has them.
 *
 * @param timeZone read on every call: it changes when the user travels.
 */
internal class ServerMarketplaceRepository(
    private val server: MarketplaceServer,
    private val dao: MarketplaceDao,
    private val transactions: DatabaseTransactions,
    private val currentUser: CurrentUser,
    private val photos: PhotoUrls,
    private val timeZone: () -> TimeZone,
) : MarketplaceRepository {

    /** One waiting change says as much as ten. */
    private val changes =
        MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** One at a time, or an older answer could replace a newer one. */
    private val refreshing = Mutex()

    /** Follows the signed-in user's orders. Never returns. */
    suspend fun run(): Nothing = retryingForever { works ->
        // A request first: it renews an expired token, and works where WebSockets are blocked.
        refresh().getOrThrow()
        server.listen {
            works()
            refresh().getOrThrow()
        }
    }

    override suspend fun page(query: ListingQuery, after: String?, limit: Int): Outcome<ListingPage> {
        val userId = currentUser.id.first()
        return when (val answer = server.listings(query.toApi(after, limit))) {
            is Outcome.Success -> outcomeOf {
                val page = answer.value
                if (query.isEverything) saveFeed(page.listings, isFirstPage = after == null, userId)
                ListingPage(page.listings.map { it.toDomain(photos) }, page.next)
            }
            is Outcome.Failure -> {
                val canBeSaved = query.isEverything && after == null && answer.error.isAboutConnection()
                val saved = if (canBeSaved) savedFeed() else emptyList()
                if (saved.isEmpty()) answer else Outcome.Success(ListingPage(saved, next = null, isSaved = true))
            }
        }
    }

    override fun observeChanges(): Flow<Unit> = changes.asSharedFlow()

    override fun observeMine(): Flow<List<ListingSummary>> = flow {
        emitRefreshed(known = dao.listings(Lists.MINE), dao.observeListings(Lists.MINE))
    }.distinctUntilChanged().map { rows -> rows.map { it.toDomain(photos) } }

    override fun observeOrders(): Flow<List<Order>> = flow {
        emitRefreshed(known = dao.orders(), dao.observeOrders())
    }.distinctUntilChanged().map { rows -> rows.map { it.toDomain(photos, timeZone()) } }

    /** What is [known] shows at once, and the server's answer replaces it. */
    private suspend fun <T> FlowCollector<List<T>>.emitRefreshed(known: List<T>, saved: Flow<List<T>>) {
        if (known.isEmpty()) refresh().getOrThrow() else emit(known)
        val refresh = flow<List<T>> { if (known.isNotEmpty()) refresh() }
        emitAll(merge(saved, refresh))
    }

    override suspend fun listing(id: ListingId): Outcome<Listing> =
        server.listing(id.value).map { it.toDomain(photos, currentUser.id.first(), timeZone()) }

    override suspend fun save(id: ListingId, draft: ListingDraft): Outcome<Unit> {
        for (photo in draft.photos.filterIsInstance<DraftPhoto.New>()) {
            val sent = server.savePhoto(photo.id, PhotoSizes.FULL, photo.full)
                .flatMap { server.savePhoto(photo.id, PhotoSizes.PREVIEW, photo.preview) }
            if (sent is Outcome.Failure) return sent
        }
        return server.save(id.value, draft.toApi()).thenShown()
    }

    override suspend fun takeDown(id: ListingId): Outcome<Unit> = server.delete(id.value).thenShown()

    override suspend fun lockers(text: String): Outcome<List<Locker>> =
        server.lockers(text.trim().take(ListingRules.MAX_SEARCH_LENGTH).ifEmpty { null })
            .map { answer -> answer.lockers.map { Locker(LockerId(it.id), it.city, it.address) } }

    override suspend fun handOver(id: OrderId): Outcome<Unit> = server.handOver(id.value).thenShownAnyway()

    override suspend fun collect(id: OrderId): Outcome<Unit> = server.collect(id.value).thenShownAnyway()

    override suspend fun confirmReceived(id: OrderId): Outcome<Unit> =
        server.confirmReceived(id.value).thenShownAnyway()

    override suspend fun cancel(id: OrderId): Outcome<Unit> = server.cancel(id.value).thenShownAnyway()

    /** When only this fails the change is still made: my listings are asked for whenever they are opened. */
    private suspend fun Outcome<Unit>.thenShown(): Outcome<Unit> = onSuccess {
        refresh()
        changes.tryEmit(Unit)
    }

    /** A step that isn't possible means that this device is behind. */
    private suspend fun Outcome<Unit>.thenShownAnyway(): Outcome<Unit> = also { answer ->
        if (answer !is Outcome.Failure || answer.error.code == MarketplaceErrorCodes.ORDER_MOVED_ON) refresh()
    }

    private suspend fun refresh(): Outcome<Unit> = refreshing.withLock {
        outcomeOf {
            val userId = currentUser.id.first() ?: return@outcomeOf
            val listings = server.myListings().getOrThrow().listings.map { it.toEntity(Lists.MINE) }
            val orders = server.orders().getOrThrow().orders.map { it.toEntity() }
            var haveOrdersChanged = false
            saveFor(userId) {
                haveOrdersChanged = dao.orders().toSet() != orders.toSet()
                dao.deleteAll(Lists.MINE)
                dao.save(listings)
                dao.deleteOrders()
                dao.saveOrders(orders)
            }
            // What is bought or sold has left the feed, or is back.
            if (haveOrdersChanged) changes.tryEmit(Unit)
        }
    }

    /** The first page starts the saved feed anew: whatever is gone from the server goes from here, too. */
    private suspend fun saveFeed(listings: List<ListingSummaryResponse>, isFirstPage: Boolean, userId: String?) =
        saveFor(userId) {
            if (isFirstPage) dao.deleteAll(Lists.FEED)
            if (dao.count(Lists.FEED) + listings.size <= MAX_SAVED) dao.save(listings.map { it.toEntity(Lists.FEED) })
        }

    /** Not after a sign-out: nothing of the user's session stays on the device (ADR-034). */
    private suspend fun saveFor(userId: String?, save: suspend () -> Unit) = transactions.write {
        if (userId != null && currentUser.id.first() == userId) save()
    }

    private suspend fun savedFeed(): List<ListingSummary> = dao.listings(Lists.FEED).map { it.toDomain(photos) }

    internal companion object {
        /** Ten pages: more than anybody scrolls through without a connection. */
        const val MAX_SAVED = 200
    }
}

private fun AppError.isAboutConnection(): Boolean = code == ClientErrorCodes.NO_CONNECTION ||
    code == ClientErrorCodes.TIMEOUT || code == CommonErrorCodes.SERVER_UNAVAILABLE
