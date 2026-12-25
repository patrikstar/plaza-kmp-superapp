package io.github.patrikstar.plaza.feature.marketplace.presentation.listing

import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.marketplace.domain.Listing
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingId
import io.github.patrikstar.plaza.feature.marketplace.domain.MarketplaceRepository
import io.github.patrikstar.plaza.feature.marketplace.presentation.navigation.MarketplaceRoute
import io.github.patrikstar.plaza.feature.marketplace.presentation.toUi
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.number
import org.koin.core.annotation.InjectedParam

/** One listing, asked for anew whenever I change one. Its seller can edit it or take it down (ADR-050). */
public class ListingViewModel internal constructor(
    @InjectedParam private val route: MarketplaceRoute.Listing,
    private val repository: MarketplaceRepository,
    private val moneyFormatter: MoneyFormatter,
    private val today: Today,
    private val navigator: Navigator,
) : MviViewModel<ListingUiState, ListingIntent, ListingEffect>(ListingUiState()) {

    private val id = ListingId(route.listingId)

    /** From here on the screen is only waiting to close: "not found" would be no news. */
    private var isTakingDown = false

    init {
        repository.observeChanges()
            .onStart { emit(Unit) }
            .filterNot { isTakingDown }
            .map { load() }
            .observeScreenContent(
                onBack = { navigator.back() },
                onValue = { listing -> if (listing == null) showNotFound() else show(listing) },
            )
    }

    override fun onIntent(intent: ListingIntent) {
        when (intent) {
            ListingIntent.EditClicked -> if (currentState.isMine) {
                navigator.navigate(MarketplaceRoute.Form(route.listingId))
            }
            ListingIntent.TakeDownClicked -> if (currentState.isMine) {
                showDialog(ListingDialog.ConfirmTakeDown(currentState.title))
            }
            ListingIntent.TakeDownConfirmed -> takeDown()
            ListingIntent.BackClicked -> navigator.back()
        }
    }

    /** `null` if it was taken down, or never was. */
    private suspend fun load(): Listing? {
        val answer = repository.listing(id)
        val isGone = answer is Outcome.Failure && answer.error.code == CommonErrorCodes.NOT_FOUND
        return if (isGone) null else answer.getOrThrow()
    }

    private fun show(listing: Listing) = reduce {
        ListingUiState(
            isLoading = false,
            title = listing.title,
            price = moneyFormatter.formatAbsolute(listing.price),
            description = listing.description,
            category = listing.category.toUi(),
            condition = listing.condition.toUi(),
            city = listing.city,
            sellerName = listing.sellerName,
            isMine = listing.isMine,
            photoUrls = listing.photos.map { it.fullUrl },
            publishedOn = listing.publishedOn.toUi(today()),
        )
    }

    private fun takeDown() {
        dismiss<ListingDialog.ConfirmTakeDown>()
        if (isTakingDown || !currentState.isMine) return
        isTakingDown = true
        launchWithLoading {
            repository.takeDown(id)
                .onSuccess { navigator.back() }
                .onError { error ->
                    isTakingDown = false
                    showError(error)
                }
        }
    }
}

private fun LocalDate.toUi(today: LocalDate) = ListingDay(
    year = year,
    month = month.number,
    day = day,
    isToday = this == today,
    isYesterday = this == today.minus(DatePeriod(days = 1)),
)
