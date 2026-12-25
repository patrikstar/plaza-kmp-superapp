package io.github.patrikstar.plaza.feature.marketplace.presentation

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Route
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
import io.github.patrikstar.plaza.feature.marketplace.domain.MarketplaceRepository
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.LocalDate

internal data object Home : Route

internal val TODAY = LocalDate(2026, 12, 25)

internal fun uah(minor: Long) = Money(minor, Currency.UAH)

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

/** Answers with what is set. A page's cursor is the index of the listing after it. */
internal class FakeMarketplaceRepository : MarketplaceRepository {
    var onSale = emptyList<ListingSummary>()
    var isOffline = false
    val queries = mutableListOf<ListingQuery>()
    val mine = MutableStateFlow(emptyList<ListingSummary>())
    val listings = mutableMapOf<ListingId, Listing>()
    val saved = mutableListOf<Pair<ListingId, ListingDraft>>()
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
