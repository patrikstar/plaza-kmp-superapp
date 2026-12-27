package io.github.patrikstar.plaza.feature.marketplace.data

import app.cash.turbine.test
import io.github.patrikstar.plaza.app.database.testing.inMemoryDatabase
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.database.transactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.ServerAddress
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingRequest
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingStatuses
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingSummaryResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.ListingsResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.LockerResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.LockersResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceApi
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceApiErrorCodes
import io.github.patrikstar.plaza.feature.marketplace.contract.MarketplaceRules
import io.github.patrikstar.plaza.feature.marketplace.contract.MyListingsResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.MyOrdersResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.OrderResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.OrderStatuses
import io.github.patrikstar.plaza.feature.marketplace.contract.ParcelResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.ParcelStatuses
import io.github.patrikstar.plaza.feature.marketplace.contract.PhotoSizes
import io.github.patrikstar.plaza.feature.marketplace.contract.SellerResponse
import io.github.patrikstar.plaza.feature.marketplace.domain.DraftPhoto
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingCategory
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingCondition
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingDraft
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingId
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingPage
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingQuery
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingRules
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingStatus
import io.github.patrikstar.plaza.feature.marketplace.domain.MarketplaceErrorCodes
import io.github.patrikstar.plaza.feature.marketplace.domain.OrderId
import io.github.patrikstar.plaza.feature.marketplace.domain.OrderStatus
import io.github.patrikstar.plaza.feature.marketplace.domain.ParcelStatus
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.asTimeZone

class ServerMarketplaceRepositoryTest {
    private val database = inMemoryDatabase()
    private val userId = MutableStateFlow<String?>("me")
    private val server = FakeMarketplaceServer()
    private val repository = ServerMarketplaceRepository(
        server = server,
        dao = database.marketplaceDao(),
        transactions = database.transactions(),
        currentUser = object : CurrentUser {
            override val id = userId
        },
        photos = PhotoUrls(ServerAddress("http://localhost:8080/")),
        timeZone = { UtcOffset(hours = 2).asTimeZone() },
    )

    @AfterTest
    fun close() = database.close()

    private suspend fun page(
        query: ListingQuery = ListingQuery.Everything,
        after: String? = null,
    ): Outcome<ListingPage> = repository.page(query, after, limit = 2)

    private suspend fun titles(query: ListingQuery = ListingQuery.Everything, after: String? = null) =
        page(query, after).getOrThrow().listings.map { it.title }

    @Test
    fun theFeedOpensWithoutAConnectionWithWhatWasSeen() = runTest {
        server.onSale = listOf(summary("e", 5), summary("d", 4), summary("c", 3), summary("b", 2))
        val first = page().getOrThrow()
        assertFalse(first.isSaved)
        assertEquals("http://localhost:8080/v1/marketplace/photos/photo-e/preview", first.listings.first().coverUrl)
        assertEquals(listOf("c", "b"), titles(after = first.next))

        server.failure = ClientErrorCodes.NO_CONNECTION
        val saved = page().getOrThrow()
        assertTrue(saved.isSaved)
        assertEquals(null, saved.next)
        assertEquals(first.listings, saved.listings.take(2))
        assertEquals(listOf("e", "d", "c", "b"), saved.listings.map { it.title })
        // Only the whole feed is saved, and only from its start.
        assertIs<Outcome.Failure>(page(after = first.next))
        assertIs<Outcome.Failure>(page(ListingQuery(text = "e")))
    }

    @Test
    fun aNewFirstPageReplacesTheSavedOnes() = runTest {
        server.onSale = listOf(summary("b", 2), summary("a", 1))
        page()
        server.onSale = listOf(summary("c", 3))
        page()

        server.failure = CommonErrorCodes.SERVER_UNAVAILABLE
        assertEquals(listOf("c"), titles())
    }

    @Test
    fun aRefusalIsNotHiddenBehindTheSavedFeed() = runTest {
        server.onSale = listOf(summary("a", 1))
        page()

        server.failure = CommonErrorCodes.RATE_LIMITED
        assertEquals(Outcome.Failure(AppError(CommonErrorCodes.RATE_LIMITED)), page())
    }

    @Test
    fun aSearchIsNotSaved() = runTest {
        server.onSale = listOf(summary("a", 1))
        page(ListingQuery(text = " bike "))
        assertEquals("bike", server.lastQuery?.text)

        server.failure = ClientErrorCodes.NO_CONNECTION
        assertIs<Outcome.Failure>(page())
    }

    @Test
    fun theFeedStopsGrowingAtItsLimit() = runTest {
        server.pageSize = 50
        server.onSale = List(300) { summary("listing-${1000 - it}", 1000L - it) }
        var next = page().getOrThrow().next
        repeat(4) { next = page(after = next).getOrThrow().next }

        server.failure = ClientErrorCodes.TIMEOUT
        assertEquals(ServerMarketplaceRepository.MAX_SAVED, titles().size)
    }

    /** The answer may come after the database was emptied. */
    @Test
    fun nothingIsSavedForSomebodyWhoSignedOutMeanwhile() = runTest {
        server.onSale = listOf(summary("a", 1))
        server.onRequest = { userId.value = null }
        page()

        server.failure = ClientErrorCodes.NO_CONNECTION
        assertIs<Outcome.Failure>(page())
    }

    @Test
    fun myListingsShowAtOnceAndThenWhatTheServerSays() = runTest {
        server.mine = listOf(summary("a", 1))
        repository.observeMine().test {
            assertEquals(listOf("a"), awaitItem().map { it.title })
        }

        server.mine = listOf(summary("b", 2), summary("a", 1))
        repository.observeMine().test {
            assertEquals(listOf("a"), awaitItem().map { it.title })
            assertEquals(listOf("b", "a"), awaitItem().map { it.title })
        }

        server.failure = ClientErrorCodes.NO_CONNECTION
        repository.observeMine().test { assertEquals(listOf("b", "a"), awaitItem().map { it.title }) }
    }

    @Test
    fun myListingsThatWereNeverLoadedAreNotShownAsNone() = runTest {
        server.failure = ClientErrorCodes.NO_CONNECTION
        repository.observeMine().test { assertEquals(ClientErrorCodes.NO_CONNECTION, AppError.from(awaitError()).code) }
    }

    @Test
    fun aListingGoesAfterItsPhotos() = runTest {
        val photo = DraftPhoto.New("new", full = byteArrayOf(1), preview = byteArrayOf(2))
        repository.observeChanges().test {
            repository.save(ListingId("bike"), draft(listOf(DraftPhoto.Kept("old"), photo))).getOrThrow()
            awaitItem()
        }

        assertEquals(listOf("new/${PhotoSizes.FULL}", "new/${PhotoSizes.PREVIEW}", "bike"), server.saved)
        assertEquals(listOf("old", "new"), server.lastRequest?.photoIds)
    }

    @Test
    fun aListingIsNotSentWithoutItsPhotos() = runTest {
        server.failure = ClientErrorCodes.TIMEOUT
        val photo = DraftPhoto.New("new", full = byteArrayOf(1), preview = byteArrayOf(2))

        assertIs<Outcome.Failure>(repository.save(ListingId("bike"), draft(listOf(photo))))
        assertEquals(emptyList(), server.saved)
    }

    @Test
    fun aListingKnowsWhetherItIsMine() = runTest {
        server.details = ListingResponse(
            id = "bike",
            seller = SellerResponse("me", "Olena"),
            title = "Bike",
            description = "",
            priceMinor = 100,
            currency = "EUR",
            category = "spaceships",
            condition = "new",
            city = "Lviv",
            photoIds = listOf("1", "2"),
            // 23:30 in UTC.
            publishedAt = 84_600_000,
        )
        val mine = repository.listing(ListingId("bike")).getOrThrow()
        assertTrue(mine.isMine)
        assertEquals("me" to "Olena", mine.sellerId to mine.sellerName)
        assertEquals(LocalDate(1970, 1, 2), mine.publishedOn)
        assertEquals("http://localhost:8080/v1/marketplace/photos/2/full", mine.photos[1].fullUrl)
        assertEquals(ListingCategory.Other, mine.category, "A newer server may know more of them")

        userId.value = "somebody else"
        assertFalse(repository.listing(ListingId("bike")).getOrThrow().isMine)
    }

    @Test
    fun ordersShowAtOnceAndThenWhatTheServerSays() = runTest {
        server.orders = listOf(order("a", OrderStatuses.PAID))
        repository.observeOrders().test {
            assertEquals(listOf(OrderStatus.Paid), awaitItem().map { it.status })
        }

        server.orders = listOf(order("a", OrderStatuses.HANDED_OVER))
        repository.observeOrders().test {
            assertEquals(listOf(OrderStatus.Paid), awaitItem().map { it.status })
            assertEquals(listOf(OrderStatus.HandedOver), awaitItem().map { it.status })
        }

        server.failure = ClientErrorCodes.NO_CONNECTION
        val saved = repository.observeOrders().first().single()
        // 23:30 in UTC.
        assertEquals(LocalDate(1970, 1, 2) to LocalDate(1970, 1, 2), saved.createdOn to saved.deadline)
        assertEquals("http://localhost:8080/v1/marketplace/photos/photo/preview", saved.coverUrl)
    }

    @Test
    fun aStepShowsWhatItChanged() = runTest {
        server.orders = listOf(order("a", OrderStatuses.HANDED_OVER))
        repository.observeOrders().first()

        repository.confirmReceived(OrderId("a")).getOrThrow()

        assertEquals(listOf("received a"), server.steps)
        assertEquals(OrderStatus.Completed, repository.observeOrders().first().single().status)
    }

    /** The other person was faster, and their signal hasn't come. */
    @Test
    fun aParcelIsKeptWithItsOrder() = runTest {
        val locker = LockerResponse("LVI01", "Lviv", "Svobody Avenue 28")
        val parcel = ParcelResponse("4821", ParcelStatuses.READY, locker, acceptedAt = 1, readyAt = 2, collectBy = 3)
        server.orders = listOf(
            order("a", OrderStatuses.SHIPPED).copy(parcel = parcel),
            order("b", OrderStatuses.PAID),
        )
        repository.observeOrders().first()
        server.failure = ClientErrorCodes.NO_CONNECTION

        val saved = repository.observeOrders().first().associateBy { it.id.value }
        assertNull(saved.getValue("b").parcel)
        val savedParcel = saved.getValue("a").parcel!!
        assertEquals(ParcelStatus.Ready to "LVI01", savedParcel.status to savedParcel.locker.id.value)
        assertNull(savedParcel.sentAt)
        assertTrue(saved.getValue("a").canCollect)
    }

    @Test
    fun anEmptySearchAsksForAllLockers() = runTest {
        assertEquals("everywhere", repository.lockers(" ").getOrThrow().single().address)
        assertEquals("Kyiv", repository.lockers(" Kyiv ").getOrThrow().single().address)
    }

    @Test
    fun aRefusedStepShowsHowTheOrderIsNow() = runTest {
        server.orders = listOf(order("a", OrderStatuses.PAID))
        repository.observeOrders().first()
        server.orders = listOf(order("a", OrderStatuses.CANCELLED))
        server.stepFailure = MarketplaceErrorCodes.ORDER_MOVED_ON

        assertIs<Outcome.Failure>(repository.handOver(OrderId("a")))
        assertEquals(OrderStatus.Cancelled, repository.observeOrders().first().single().status)
    }

    /** What is bought leaves the feed, and is no longer for sale among mine. */
    @Test
    fun theServersSignalRefreshesOrdersAndMineAndTellsTheFeed() = runTest {
        server.mine = listOf(summary("a", 1))
        backgroundScope.launch { repository.run() }
        repository.observeMine().first { it.isNotEmpty() }

        repository.observeChanges().test {
            server.mine = listOf(summary("a", 1).copy(status = ListingStatuses.RESERVED))
            server.orders = listOf(order("a", OrderStatuses.PAID))
            server.signals.emit(Unit)
            awaitItem()
            // Nothing new: the feed stays where it is.
            server.signals.emit(Unit)
            expectNoEvents()
        }
        assertEquals(listOf(ListingStatus.Reserved), repository.observeMine().first().map { it.status })
        assertEquals(1, repository.observeOrders().first().size)
    }

    @Test
    fun theRulesAreTheServers() {
        assertEquals(MarketplaceRules.MAX_TITLE_LENGTH, ListingRules.MAX_TITLE_LENGTH)
        assertEquals(MarketplaceRules.MAX_DESCRIPTION_LENGTH, ListingRules.MAX_DESCRIPTION_LENGTH)
        assertEquals(MarketplaceRules.MAX_CITY_LENGTH, ListingRules.MAX_CITY_LENGTH)
        assertEquals(MarketplaceRules.MAX_PHOTOS, ListingRules.MAX_PHOTOS)
        assertEquals(MarketplaceRules.MAX_SEARCH_LENGTH, ListingRules.MAX_SEARCH_LENGTH)
        assertEquals(MarketplaceRules.MAX_PRICE_MINOR, ListingRules.MAX_PRICE_MINOR)
        assertEquals(MarketplaceRules.CURRENCIES, ListingRules.currencies.map { it.code })
        assertEquals(MarketplaceApiErrorCodes.ACCOUNT_NEEDED, MarketplaceErrorCodes.ACCOUNT_NEEDED)
        assertEquals(MarketplaceApiErrorCodes.LISTING_RESERVED, MarketplaceErrorCodes.LISTING_RESERVED)
        assertEquals(MarketplaceApiErrorCodes.ORDER_MOVED_ON, MarketplaceErrorCodes.ORDER_MOVED_ON)
    }

    private fun draft(photos: List<DraftPhoto>) = ListingDraft(
        title = "Bike",
        description = "",
        price = Money(100, Currency.UAH),
        category = ListingCategory.Sport,
        condition = ListingCondition.Used,
        city = "Lviv",
        photos = photos,
    )
}

private fun summary(id: String, publishedAt: Long) = ListingSummaryResponse(
    id = id,
    title = id,
    priceMinor = 100_00,
    currency = "UAH",
    category = "sport",
    condition = "used",
    city = "Lviv",
    coverPhotoId = "photo-$id",
    publishedAt = publishedAt,
)

/** From Marko, bought at 23:30 in UTC. */
private fun order(id: String, status: String) = OrderResponse(
    id = id,
    listingId = "bike",
    title = "Bike",
    coverPhotoId = "photo",
    priceMinor = 100_00,
    currency = "UAH",
    isMineToSell = false,
    personId = "marko",
    personName = "Marko",
    status = status,
    createdAt = 84_600_000,
    deadline = 84_600_000,
)

/** Pages end at an index of [onSale]. With a [failure] every request fails. */
private class FakeMarketplaceServer : MarketplaceServer {
    var onSale = emptyList<ListingSummaryResponse>()
    var mine = emptyList<ListingSummaryResponse>()
    var details: ListingResponse? = null
    var failure: String? = null
    var pageSize = 2
    var onRequest: () -> Unit = {}
    var lastQuery: MarketplaceApi.Listings? = null
    var lastRequest: ListingRequest? = null
    val saved = mutableListOf<String>()
    var orders = emptyList<OrderResponse>()
    var stepFailure: String? = null
    val steps = mutableListOf<String>()
    val signals = MutableSharedFlow<Unit>()

    private fun <T> answer(value: () -> T): Outcome<T> {
        onRequest()
        return failure?.let { Outcome.Failure(AppError(it)) } ?: Outcome.Success(value())
    }

    override suspend fun listings(query: MarketplaceApi.Listings) = answer {
        lastQuery = query
        val from = query.after?.toInt() ?: 0
        val to = minOf(from + pageSize, onSale.size)
        ListingsResponse(onSale.subList(from, to), next = if (to < onSale.size) to.toString() else null)
    }

    override suspend fun myListings() = answer { MyListingsResponse(mine) }

    override suspend fun listing(id: String) = answer { checkNotNull(details) }

    override suspend fun save(id: String, listing: ListingRequest) = answer {
        lastRequest = listing
        saved += id
    }

    override suspend fun delete(id: String) = answer { mine = mine.filter { it.id != id } }

    override suspend fun savePhoto(id: String, size: String, jpeg: ByteArray) = answer { saved += "$id/$size" }

    override suspend fun orders() = answer { MyOrdersResponse(orders) }

    override suspend fun lockers(text: String?) = answer {
        LockersResponse(listOf(LockerResponse("LVI01", "Lviv", text ?: "everywhere")))
    }

    override suspend fun collect(orderId: String) = step("collected", orderId, OrderStatuses.HANDED_OVER)

    override suspend fun handOver(orderId: String) = step("handed over", orderId, OrderStatuses.HANDED_OVER)

    override suspend fun confirmReceived(orderId: String) = step("received", orderId, OrderStatuses.COMPLETED)

    override suspend fun cancel(orderId: String) = step("cancelled", orderId, OrderStatuses.CANCELLED)

    private fun step(name: String, id: String, status: String): Outcome<Unit> {
        stepFailure?.let { return Outcome.Failure(AppError(it)) }
        return answer {
            steps += "$name $id"
            orders = orders.map { if (it.id == id) it.copy(status = status) else it }
        }
    }

    override suspend fun listen(onChange: suspend () -> Unit) = signals.collect { onChange() }
}
