package io.github.patrikstar.plaza.feature.marketplace.presentation.listing

import androidx.lifecycle.viewModelScope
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
import io.github.patrikstar.plaza.feature.marketplace.domain.MarketplaceErrorCodes
import io.github.patrikstar.plaza.feature.marketplace.domain.MarketplaceRepository
import io.github.patrikstar.plaza.feature.marketplace.domain.Order
import io.github.patrikstar.plaza.feature.marketplace.domain.OrderStatus
import io.github.patrikstar.plaza.feature.marketplace.presentation.navigation.MarketplaceRoute
import io.github.patrikstar.plaza.feature.marketplace.presentation.toUi
import io.github.patrikstar.plaza.feature.transfers.api.FixedAmount
import io.github.patrikstar.plaza.feature.transfers.api.TransfersRoute
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import org.koin.core.annotation.InjectedParam

/**
 * One listing, asked for anew whenever I change one or an order moves on. Its seller can edit it or take it down, anybody
 * else can buy it or write to the seller (ADR-050).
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

    private var listing: Listing? = null

    /**
     * Becomes the order's id. The same one until there is that order: after a lost answer the user may start again, and
     * must not pay twice.
     */
    private var purchaseId = Uuid.random().toString()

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
        // Without them the listing still opens.
        repository.observeOrders().onEach(::show).catch {}.launchIn(viewModelScope)
    }

    override fun onIntent(intent: ListingIntent) {
        when (intent) {
            is ListingIntent.WriteClicked -> write(intent.text)
            ListingIntent.BuyClicked -> buy()
            ListingIntent.OrderClicked -> currentState.orderId?.let { navigator.navigate(MarketplaceRoute.Order(it)) }
            ListingIntent.EditClicked -> if (currentState.canEdit) {
                navigator.navigate(MarketplaceRoute.Form(route.listingId))
            }
            ListingIntent.TakeDownClicked -> if (currentState.canTakeDown) {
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
        this.listing = listing
        reduce { listing.toUi(orderId) }
    }

    private fun show(orders: List<Order>) {
        if (orders.any { it.id.value == purchaseId }) purchaseId = Uuid.random().toString()
        val order = orders.firstOrNull { it.listingId == id && it.status != OrderStatus.Cancelled }
        reduce { copy(orderId = order?.id?.value) }
    }

    private fun buy() {
        val listing = listing?.takeIf { currentState.canBuy } ?: return
        navigator.navigate(
            TransfersRoute.PayHeld(
                paymentId = purchaseId,
                personId = listing.sellerId,
                personName = listing.sellerName,
                amount = with(listing.price) { FixedAmount(amountMinor, currency.code, currency.fractionDigits) },
                title = listing.title,
                heldFor = listing.id.value,
            ),
        )
    }

    private fun Listing.toUi(orderId: String?) = ListingUiState(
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
        status = status.toUi(),
        orderId = orderId,
    )

    private fun write(text: String) {
        val personId = listing?.takeUnless { it.isMine }?.sellerId ?: return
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
        if (isTakingDown || !currentState.canTakeDown) return
        isTakingDown = true
        launchWithLoading {
            repository.takeDown(id)
                .onSuccess { navigator.back() }
                .onError { error ->
                    isTakingDown = false
                    if (error.code == MarketplaceErrorCodes.LISTING_RESERVED) {
                        showDialog(ListingDialog.Reserved)
                    } else {
                        showError(error)
                    }
                }
        }
    }
}
