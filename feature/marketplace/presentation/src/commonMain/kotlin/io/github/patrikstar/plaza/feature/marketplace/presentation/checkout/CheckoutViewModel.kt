package io.github.patrikstar.plaza.feature.marketplace.presentation.checkout

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.marketplace.domain.Listing
import io.github.patrikstar.plaza.feature.marketplace.domain.ListingId
import io.github.patrikstar.plaza.feature.marketplace.domain.Locker
import io.github.patrikstar.plaza.feature.marketplace.domain.MarketplaceRepository
import io.github.patrikstar.plaza.feature.marketplace.presentation.navigation.MarketplaceRoute
import io.github.patrikstar.plaza.feature.transfers.api.FixedAmount
import io.github.patrikstar.plaza.feature.transfers.api.TransfersRoute
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.uuid.Uuid
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam

/**
 * Before the payment: I meet the seller, or the thing comes to a parcel locker (ADR-051). Transfers takes the money, and
 * the order that begins with it replaces this screen.
 */
public class CheckoutViewModel internal constructor(
    @InjectedParam private val route: MarketplaceRoute.Checkout,
    private val repository: MarketplaceRepository,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<CheckoutUiState, CheckoutIntent, CheckoutEffect>(CheckoutUiState()) {

    /**
     * Becomes the order's id. The same one as long as the screen is open: after a lost answer the user may pay again, and
     * must not pay twice. Opened anew it can't either: the first payment has reserved the listing.
     */
    private val purchaseId = Uuid.random().toString()
    private var listing: Listing? = null
    private var searchJob: Job? = null

    init {
        flow { emit(repository.listing(ListingId(route.listingId)).getOrThrow()) }
            .observeScreenContent(onBack = { navigator.back() }, onValue = ::show)
        // The payment sheet lies above this screen until it is closed. Without the orders the listing leads to the new one.
        combine(repository.observeOrders(), navigator.backStack) { orders, backStack ->
            backStack.last() == route && orders.any { it.id.value == purchaseId }
        }
            .onEach { isBought -> if (isBought) navigator.replaceCurrent(MarketplaceRoute.Order(purchaseId)) }
            .catch {}
            .launchIn(viewModelScope)
    }

    override fun onIntent(intent: CheckoutIntent) {
        when (intent) {
            is CheckoutIntent.WaySelected -> {
                reduce { copy(way = intent.way) }
                if (intent.way == DeliveryWayUi.Locker && currentState.lockers.isEmpty()) findLockers()
            }
            is CheckoutIntent.SearchTextChanged -> {
                reduce { copy(searchText = intent.text) }
                findLockers(after = SEARCH_DELAY)
            }
            is CheckoutIntent.LockerSelected -> reduce { copy(locker = intent.locker) }
            CheckoutIntent.LockersRetried -> findLockers()
            CheckoutIntent.PayClicked -> pay()
            CheckoutIntent.BackClicked -> navigator.back()
        }
    }

    private fun show(listing: Listing) {
        this.listing = listing
        reduce {
            copy(
                isLoading = false,
                title = listing.title,
                price = moneyFormatter.formatAbsolute(listing.price),
                coverUrl = listing.photos.first().previewUrl,
                sellerName = listing.sellerName,
                city = listing.city,
            )
        }
    }

    private fun findLockers(after: Duration = Duration.ZERO) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(after)
            reduce { copy(areLockersLoading = true, haveLockersFailed = false) }
            repository.lockers(currentState.searchText)
                .onSuccess { found ->
                    reduce { copy(lockers = found.map { it.toUi() }.withChosen(locker), areLockersLoading = false) }
                }
                .onError { reduce { copy(areLockersLoading = false, haveLockersFailed = true) } }
        }
    }

    private fun pay() {
        val listing = listing?.takeIf { currentState.canPay } ?: return
        navigator.navigate(
            TransfersRoute.PayHeld(
                paymentId = purchaseId,
                personId = listing.sellerId,
                personName = listing.sellerName,
                amount = with(listing.price) { FixedAmount(amountMinor, currency.code, currency.fractionDigits) },
                title = listing.title,
                heldFor = listing.id.value,
                heldTerms = currentState.locker?.id?.takeIf { currentState.way == DeliveryWayUi.Locker },
            ),
        )
    }

    internal companion object {
        /** As in the feed. */
        val SEARCH_DELAY: Duration = 300.milliseconds
    }
}

private fun List<LockerUi>.withChosen(locker: LockerUi?) = if (locker == null ||
    locker in this
) {
    this
} else {
    listOf(locker) + this
}

private fun Locker.toUi() = LockerUi(id.value, city, address)
