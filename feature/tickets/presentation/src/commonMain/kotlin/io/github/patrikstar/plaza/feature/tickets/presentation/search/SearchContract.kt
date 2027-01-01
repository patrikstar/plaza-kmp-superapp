package io.github.patrikstar.plaza.feature.tickets.presentation.search

import io.github.patrikstar.plaza.core.presentation.format.DateUi
import io.github.patrikstar.plaza.feature.tickets.presentation.CityUi
import io.github.patrikstar.plaza.feature.tickets.presentation.EventUi
import io.github.patrikstar.plaza.feature.tickets.presentation.orders.TicketOrderItem

/**
 * @property days that tickets are sold for, today first.
 * @property hold seats that wait for my payment.
 * @property next my next trip.
 */
public data class SearchUiState(
    val isLoading: Boolean = true,
    val cities: List<CityUi> = emptyList(),
    val from: CityUi? = null,
    val to: CityUi? = null,
    val days: List<DayItem> = emptyList(),
    val epochDay: Long? = null,
    val hold: HoldItem? = null,
    val next: TicketOrderItem? = null,
) {
    val canSearch: Boolean get() = from != null && to != null && epochDay != null
}

/** @property daysLeft `0` is today. */
public data class DayItem(val epochDay: Long, val daysLeft: Int, val date: DateUi)

public data class HoldItem(val orderId: String, val event: EventUi, val secondsLeft: Int)

public sealed interface SearchIntent {
    public data class FromSelected(val cityId: String) : SearchIntent
    public data class ToSelected(val cityId: String) : SearchIntent
    public data object SwapClicked : SearchIntent
    public data class DaySelected(val epochDay: Long) : SearchIntent
    public data object SearchClicked : SearchIntent
    public data object HoldClicked : SearchIntent
    public data class OrderClicked(val orderId: String) : SearchIntent
    public data object MyTicketsClicked : SearchIntent
    public data object BackClicked : SearchIntent
}

public sealed interface SearchEffect
