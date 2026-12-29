package io.github.patrikstar.plaza.feature.marketplace.presentation

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.core.testing.uah
import io.github.patrikstar.plaza.feature.chat.api.DirectChats
import io.github.patrikstar.plaza.feature.marketplace.domain.Listing
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingCategory
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingCondition
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingDraft
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingId
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingPage
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingPhoto
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingQuery
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingSummary
import io.github.patrikstar.plaza.feature.marketplace.domain.Locker
import io.github.patrikstar.plaza.feature.marketplace.domain.LockerId
import io.github.patrikstar.plaza.feature.marketplace.domain.MarketplaceRepository
import io.github.patrikstar.plaza.feature.marketplace.domain.Order
import io.github.patrikstar.plaza.feature.marketplace.domain.OrderId
import io.github.patrikstar.plaza.feature.marketplace.domain.OrderStatus
import io.github.patrikstar.plaza.feature.marketplace.domain.Parcel
import io.github.patrikstar.plaza.feature.marketplace.domain.ParcelStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

internal data object Home : Route

internal val TODAY = LocalDate(2026, 12, 25)

internal fun summary(id: String, title: String = id) = ListingSummary(
    id = ListingId(id),
    title = title,
    price = uah(100_00),
    category = ListingCategory.Sport,
    condition = ListingCondition.Used,
    city = "Lviv",
    coverUrl = "https://plaza.example/$id",
)

internal val BIKE = Listing(
    id = ListingId("bike"),
    sellerId = "marko",
    sellerName = "Marko",
    isMine = false,
    title = "City bike",
    description = "Seven gears",
    price = uah(6_500_00),
    category = ListingCategory.Sport,
    condition = ListingCondition.Used,
    city = "Lviv",
    photos = listOf("1", "2").map { ListingPhoto(it, fullUrl = "full/$it", previewUrl = "preview/$it") },
    publishedOn = LocalDate(2026, 12, 24),
)

internal val PURCHASE = Order(
    id = OrderId("order"),
    listingId = BIKE.id,
    title = "City bike",
    price = uah(6_500_00),
    coverUrl = "preview/1",
    isMineToSell = false,
    personId = "marko",
    personName = "Marko",
    status = OrderStatus.Paid,
    createdOn = LocalDate(2026, 12, 24),
    deadline = LocalDate(2026, 12, 31),
    endedBy = null,
)

internal val LOCKER = Locker(LockerId("LVI01"), "Lviv", "Svobody Avenue 28")

internal val PARCEL = Parcel(
    number = "482105739164",
    status = ParcelStatus.Ready,
    locker = LOCKER,
    acceptedAt = LocalDateTime(2026, 12, 24, 9, 5),
    sentAt = LocalDateTime(2026, 12, 24, 18, 0),
    readyAt = LocalDateTime(2026, 12, 25, 8, 30),
    collectBy = LocalDate(2026, 12, 28),
)

/** Answers with what is set. A page's cursor is the index of the listing after it. */
internal class FakeMarketplaceRepository : MarketplaceRepository {
    var refreshOutcome: Outcome<Unit> = Outcome.Success(Unit)
    var refreshes = 0

    override suspend fun refresh(): Outcome<Unit> {
        refreshes++
        return refreshOutcome
    }

    var onSale = emptyList<ListingSummary>()
    var isOffline = false
    val queries = mutableListOf<ListingQuery>()
    val mine = MutableStateFlow(emptyList<ListingSummary>())
    val listings = mutableMapOf<ListingId, Listing>()
    val saved = mutableListOf<Pair<ListingId, ListingDraft>>()
    val orders = MutableStateFlow(emptyList<Order>())
    var lockers = listOf(LOCKER)
    val lockerSearches = mutableListOf<String>()

    /** What was done with an order, in order. */
    val steps = mutableListOf<String>()
    var failure: AppError? = null
    private val changes = MutableSharedFlow<Unit>()

    override suspend fun page(query: ListingQuery, after: String?, limit: Int): Outcome<ListingPage> {
        queries += query
        failure?.let { return Outcome.Failure(it) }
        val from = after?.toInt() ?: 0
        val to = minOf(from + limit, onSale.size)
        return Outcome.Success(
            ListingPage(onSale.subList(from, to), if (to < onSale.size) to.toString() else null, isOffline),
        )
    }

    override fun observeChanges(): Flow<Unit> = changes

    override fun observeMine(): Flow<List<ListingSummary>> = mine

    override suspend fun listing(id: ListingId): Outcome<Listing> =
        listings[id]?.let { Outcome.Success(it) } ?: Outcome.Failure(AppError(CommonErrorCodes.NOT_FOUND))

    override suspend fun save(id: ListingId, draft: ListingDraft): Outcome<Unit> {
        saved += id to draft
        failure?.let { return Outcome.Failure(it) }
        change()
        return Outcome.Success(Unit)
    }

    override suspend fun takeDown(id: ListingId): Outcome<Unit> {
        failure?.let { return Outcome.Failure(it) }
        listings -= id
        change()
        return Outcome.Success(Unit)
    }

    override fun observeOrders(): Flow<List<Order>> = orders

    override suspend fun lockers(text: String): Outcome<List<Locker>> {
        lockerSearches += text
        return failure?.let { Outcome.Failure(it) } ?: Outcome.Success(lockers)
    }

    override suspend fun collect(id: OrderId): Outcome<Unit> = step("collect", id)

    override suspend fun handOver(id: OrderId): Outcome<Unit> = step("handOver", id)

    override suspend fun confirmReceived(id: OrderId): Outcome<Unit> = step("confirmReceived", id)

    override suspend fun cancel(id: OrderId): Outcome<Unit> = step("cancel", id)

    private fun step(name: String, id: OrderId): Outcome<Unit> {
        steps += "$name ${id.value}"
        return failure?.let { Outcome.Failure(it) } ?: Outcome.Success(Unit)
    }

    suspend fun change() = changes.emit(Unit)
}

internal class FakeDirectChats : DirectChats {
    val opened = mutableListOf<String>()
    var failure: AppError? = null

    /** Runs before the answer: what happens while the user waits. */
    var onOpen: () -> Unit = {}

    override suspend fun open(personId: String): Outcome<String> {
        opened += personId
        onOpen()
        return failure?.let { Outcome.Failure(it) } ?: Outcome.Success("$personId-chat")
    }
}
