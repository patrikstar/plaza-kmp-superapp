package io.github.patrikstar.plaza.feature.marketplace.presentation.orders

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.marketplace.domain.MarketplaceRepository
import io.github.patrikstar.plaza.feature.marketplace.domain.Order
import io.github.patrikstar.plaza.feature.marketplace.domain.OrderStatus
import io.github.patrikstar.plaza.feature.marketplace.domain.ParcelStatus
import io.github.patrikstar.plaza.feature.marketplace.presentation.navigation.MarketplaceRoute

/** What I have bought and sold, the newest first (ADR-050). */
public class OrdersViewModel internal constructor(
    private val repository: MarketplaceRepository,
    private val moneyFormatter: MoneyFormatter,
    private val navigator: Navigator,
) : MviViewModel<OrdersUiState, OrdersIntent, OrdersEffect>(OrdersUiState()) {

    init {
        repository.observeOrders().observeScreenContent(
            onBack = { navigator.back() },
            onValue = { orders -> reduce { copy(isLoading = false, orders = orders.map { it.toItem() }) } },
        )
    }

    override suspend fun refreshContent(): Outcome<Unit> = repository.refresh()

    override fun onIntent(intent: OrdersIntent) {
        when (intent) {
            is OrdersIntent.OrderClicked -> navigator.navigate(MarketplaceRoute.Order(intent.orderId))
            OrdersIntent.BackClicked -> navigator.back()
        }
    }

    private fun Order.toItem() = OrderItem(
        id = id.value,
        title = title,
        price = moneyFormatter.formatAbsolute(price),
        coverUrl = coverUrl,
        personName = personName,
        isMineToSell = isMineToSell,
        status = statusUi,
        needsMe = canHandOver || canCollect || canConfirmReceived,
        isByParcel = parcel != null,
    )
}

internal val Order.statusUi: OrderStatusUi get() = when (status) {
    OrderStatus.Paid -> OrderStatusUi.Paid
    OrderStatus.Shipped ->
        if (parcel?.status == ParcelStatus.Ready) OrderStatusUi.Ready else OrderStatusUi.Shipped
    OrderStatus.HandedOver -> OrderStatusUi.HandedOver
    OrderStatus.Completed -> OrderStatusUi.Completed
    OrderStatus.Cancelled -> OrderStatusUi.Cancelled
}
