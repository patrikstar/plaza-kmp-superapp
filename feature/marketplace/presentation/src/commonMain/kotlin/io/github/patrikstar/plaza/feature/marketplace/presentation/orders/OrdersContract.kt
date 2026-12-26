package io.github.patrikstar.plaza.feature.marketplace.presentation.orders

public data class OrdersUiState(
    val isLoading: Boolean = true,
    val orders: List<OrderItem> = emptyList(),
)

/**
 * @property needsMe the next step is mine.
 * @property isByParcel the two people don't meet.
 */
public data class OrderItem(
    val id: String,
    val title: String,
    val price: String,
    val coverUrl: String?,
    val personName: String,
    val isMineToSell: Boolean,
    val status: OrderStatusUi,
    val needsMe: Boolean,
    val isByParcel: Boolean = false,
)

/** [Ready]: shipped, and in the buyer's locker. */
public enum class OrderStatusUi { Paid, Shipped, Ready, HandedOver, Completed, Cancelled }

public sealed interface OrdersIntent {
    public data class OrderClicked(val orderId: String) : OrdersIntent
    public data object BackClicked : OrdersIntent
}

public sealed interface OrdersEffect
