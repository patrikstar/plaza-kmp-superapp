package io.github.patrikstar.plaza.feature.marketplace.presentation.order

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.chat.api.ChatRoute
import io.github.patrikstar.plaza.feature.chat.api.DirectChats
import io.github.patrikstar.plaza.feature.marketplace.domain.MarketplaceErrorCodes
import io.github.patrikstar.plaza.feature.marketplace.domain.MarketplaceRepository
import io.github.patrikstar.plaza.feature.marketplace.domain.Order
import io.github.patrikstar.plaza.feature.marketplace.domain.OrderEnder
import io.github.patrikstar.plaza.feature.marketplace.domain.OrderId
import io.github.patrikstar.plaza.feature.marketplace.domain.Parcel
import io.github.patrikstar.plaza.feature.marketplace.domain.ParcelStatus
import io.github.patrikstar.plaza.feature.marketplace.presentation.navigation.MarketplaceRoute
import io.github.patrikstar.plaza.feature.marketplace.presentation.orders.statusUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.toUi
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import org.koin.core.annotation.InjectedParam

/**
 * One purchase or sale, and the step that is mine: the seller hands the thing over, or sends it and the buyer collects it
 * (ADR-051). Then the buyer confirms that they have it, and the money that was held goes to the seller (ADR-050).
 */
public class OrderViewModel internal constructor(
    @InjectedParam private val route: MarketplaceRoute.Order,
    private val repository: MarketplaceRepository,
    private val directChats: DirectChats,
    private val moneyFormatter: MoneyFormatter,
    private val today: Today,
    private val navigator: Navigator,
) : MviViewModel<OrderUiState, OrderIntent, OrderEffect>(OrderUiState()) {

    private val id = OrderId(route.orderId)
    private var order: Order? = null
    private var isWorking = false

    init {
        repository.observeOrders()
            .map { orders -> orders.find { it.id == id } }
            .observeScreenContent(
                onBack = { navigator.back() },
                onValue = { order -> if (order == null) showNotFound() else show(order) },
            )
    }

    override suspend fun refreshContent(): Outcome<Unit> = repository.refresh()

    override fun onIntent(intent: OrderIntent) {
        val order = order
        when (intent) {
            OrderIntent.BackClicked -> navigator.back()
            OrderIntent.HandOverClicked -> if (order?.canHandOver == true) step { repository.handOver(id) }
            OrderIntent.CollectClicked -> if (order?.canCollect == true) step { repository.collect(id) }
            OrderIntent.ReceivedClicked -> if (order?.canConfirmReceived == true) {
                showDialog(OrderDialog.ConfirmReceived(currentState.price, order.personName))
            }
            OrderIntent.ReceivedConfirmed -> {
                dismiss<OrderDialog.ConfirmReceived>()
                if (order?.canConfirmReceived == true) step { repository.confirmReceived(id) }
            }
            OrderIntent.CancelClicked -> if (order?.canCancel == true) {
                showDialog(OrderDialog.ConfirmCancel(order.isMineToSell))
            }
            OrderIntent.CancelConfirmed -> {
                dismiss<OrderDialog.ConfirmCancel>()
                if (order?.canCancel == true) step { repository.cancel(id) }
            }
            // Its photos went with the listing.
            OrderIntent.ListingClicked -> if (order?.coverUrl != null) {
                navigator.navigate(MarketplaceRoute.Listing(order.listingId.value))
            }
            is OrderIntent.WriteClicked -> if (order != null) write(order.personId, intent.text)
        }
    }

    private fun show(order: Order) {
        this.order = order
        reduce {
            OrderUiState(
                isLoading = false,
                title = order.title,
                price = moneyFormatter.formatAbsolute(order.price),
                coverUrl = order.coverUrl,
                isMineToSell = order.isMineToSell,
                personName = order.personName,
                status = order.statusUi,
                createdOn = order.createdOn.toUi(today()),
                deadline = order.deadline?.toUi(today()),
                endedBy = order.endedBy?.toUi(),
                parcel = order.parcel?.toUi(today()),
                canHandOver = order.canHandOver,
                canCollect = order.canCollect,
                canConfirmReceived = order.canConfirmReceived,
                canCancel = order.canCancel,
            )
        }
    }

    private fun step(action: suspend () -> Outcome<Unit>) {
        if (isWorking) return
        isWorking = true
        launchWithLoading {
            try {
                action().onError { error ->
                    if (error.code == MarketplaceErrorCodes.ORDER_MOVED_ON) {
                        showDialog(OrderDialog.MovedOn)
                    } else {
                        showError(error)
                    }
                }
            } finally {
                isWorking = false
            }
        }
    }

    private fun write(personId: String, text: String) = launchWithLoading {
        directChats.open(personId)
            .onSuccess { conversationId ->
                // The user may have left meanwhile.
                if (navigator.current == route) navigator.navigate(ChatRoute.Conversation(conversationId, text))
            }
            .onError { showError(it) }
    }
}

private fun OrderEnder.toUi(): OrderEnderUi = when (this) {
    OrderEnder.Buyer -> OrderEnderUi.Buyer
    OrderEnder.Seller -> OrderEnderUi.Seller
    OrderEnder.Deadline -> OrderEnderUi.Deadline
    OrderEnder.Delivery -> OrderEnderUi.Delivery
}

private fun Parcel.toUi(today: LocalDate): ParcelUi {
    val steps = listOf(
        ParcelStepKindUi.Accepted to acceptedAt,
        ParcelStepKindUi.InTransit to sentAt,
        ParcelStepKindUi.Ready to readyAt,
        ParcelStepKindUi.Collected to collectedAt,
    )
    // Nothing more will happen to one that went back, or was never sent.
    val isOver = status == ParcelStatus.Returned || status == ParcelStatus.Cancelled
    return ParcelUi(
        number = number.chunked(NUMBER_GROUP).joinToString(" "),
        lockerId = locker.id.value,
        city = locker.city,
        address = locker.address,
        steps = steps.filter { (_, at) -> at != null || !isOver }
            .map { (kind, at) -> ParcelStepUi(kind, at?.toUi(today)) },
        collectBy = collectBy?.toUi(today),
    )
}

private const val NUMBER_GROUP = 4
