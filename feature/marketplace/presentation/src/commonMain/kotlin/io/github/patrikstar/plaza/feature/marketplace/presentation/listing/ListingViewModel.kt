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
import io.github.patrikstar.plaza.feature.chat.api.ChatRoute
import io.github.patrikstar.plaza.feature.chat.api.DirectChats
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

/**
 * One listing, asked for anew whenever I change one. Its seller can edit it or take it down, anybody else can write to
 * the seller (ADR-050).
 */
public class ListingViewModel internal constructor(
    @InjectedParam private val route: MarketplaceRoute.Listing,
    private val repository: MarketplaceRepository,
    private val directChats: DirectChats,
    private val moneyFormatter: MoneyFormatter,
    private val today: Today,
    private val navigator: Navigator,
) : MviViewModel<ListingUiState, ListingIntent, ListingEffect>(ListingUiState()) {

    private val id = ListingId(route.listingId)

    /** Known once the listing is loaded. */
    private var sellerId: String? = null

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
            is ListingIntent.WriteClicked -> write(intent.text)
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

    private fun show(listing: Listing) {
        sellerId = listing.sellerId
        reduce { listing.toUi() }
    }

    private fun Listing.toUi() = ListingUiState(
        isLoading = false,
        title = title,
        price = moneyFormatter.formatAbsolute(price),
        description = description,
        category = category.toUi(),
        condition = condition.toUi(),
        city = city,
        sellerName = sellerName,
        isMine = isMine,
        photoUrls = photos.map { it.fullUrl },
        publishedOn = publishedOn.toUi(today()),
    )

    private fun write(text: String) {
        val personId = sellerId?.takeUnless { currentState.isMine } ?: return
        launchWithLoading {
            directChats.open(personId)
                .onSuccess { conversationId ->
                    // The user may have left meanwhile.
                    if (navigator.current == route) navigator.navigate(ChatRoute.Conversation(conversationId, text))
                }
                .onError { error ->
                    // The listing went with its seller's account.
                    if (error.code == DirectChats.PERSON_NOT_FOUND) showNotFound() else showError(error)
                }
        }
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
