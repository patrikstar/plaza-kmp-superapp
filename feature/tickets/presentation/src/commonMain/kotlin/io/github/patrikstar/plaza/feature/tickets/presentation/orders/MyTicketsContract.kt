package io.github.patrikstar.plaza.feature.tickets.presentation.orders

import io.github.patrikstar.plaza.feature.tickets.domain.OrderStatus
import io.github.patrikstar.plaza.feature.tickets.domain.TicketOrder
import io.github.patrikstar.plaza.feature.tickets.presentation.EventUi
import io.github.patrikstar.plaza.feature.tickets.presentation.toUi

/**
 * @property coming the next one first.
 * @property past what is over or was given back, the last one first.
 */
public data class MyTicketsUiState(
    val isLoading: Boolean = true,
    val coming: List<TicketOrderItem> = emptyList(),
    val past: List<TicketOrderItem> = emptyList(),
) {
    val isEmpty: Boolean get() = !isLoading && coming.isEmpty() && past.isEmpty()
}

public data class TicketOrderItem(val id: String, val event: EventUi, val tickets: Int, val isRefunded: Boolean)

public sealed interface MyTicketsIntent {
    public data class OrderClicked(val orderId: String) : MyTicketsIntent
    public data object BackClicked : MyTicketsIntent
}

public sealed interface MyTicketsEffect

internal fun TicketOrder.toItem() =
    TicketOrderItem(id.value, event.toUi(), tickets.size, isRefunded = status == OrderStatus.Refunded)
