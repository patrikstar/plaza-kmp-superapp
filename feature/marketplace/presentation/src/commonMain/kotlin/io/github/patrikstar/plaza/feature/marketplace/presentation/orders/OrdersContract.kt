package io.github.patrikstar.plaza.feature.marketplace.presentation.orders

public data class OrdersUiState(
    val isLoading: Boolean = true,
    val orders: List<OrderItem> = emptyList(),
)

/** @property needsMe the next step is mine. */
public data class OrderItem(
    val id: String,
    val title: String,
    val price: String,
    val coverUrl: String?,
    val personName: String,
    val isMineToSell: Boolean,
    val status: OrderStatusUi,
    val needsMe: Boolean,
)

public enum class OrderStatusUi { Paid, HandedOver, Completed, Cancelled }

public sealed interface OrdersIntent {
    public data class OrderClicked(val orderId: String) : OrdersIntent
    public data object BackClicked : OrdersIntent
}

public sealed interface OrdersEffect
