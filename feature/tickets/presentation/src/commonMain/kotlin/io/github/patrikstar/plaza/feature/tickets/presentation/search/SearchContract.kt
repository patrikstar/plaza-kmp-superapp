package io.github.patrikstar.plaza.feature.tickets.presentation.search

import io.github.patrikstar.plaza.feature.tickets.presentation.CityUi
import io.github.patrikstar.plaza.feature.tickets.presentation.DayItem
import io.github.patrikstar.plaza.feature.tickets.presentation.EventUi
import io.github.patrikstar.plaza.feature.tickets.presentation.FilmUi
import io.github.patrikstar.plaza.feature.tickets.presentation.orders.TicketOrderItem

/**
 * @property kind what I look for; each has its own part of this state.
 * @property films what is on.
 * @property days that tickets for trains are sold for, today first.
 * @property hold seats that wait for my payment.
 * @property next what I go to next, of any kind.
 */
public data class SearchUiState(
    val kind: TicketKindUi = TicketKindUi.Trains,
    val isLoading: Boolean = true,
    val cities: List<CityUi> = emptyList(),
    val from: CityUi? = null,
    val to: CityUi? = null,
    val days: List<DayItem> = emptyList(),
    val epochDay: Long? = null,
    val films: List<FilmUi> = emptyList(),
    val hold: HoldItem? = null,
    val next: TicketOrderItem? = null,
) {
    val canSearch: Boolean get() = from != null && to != null && epochDay != null
}

public enum class TicketKindUi { Trains, Cinema }

public data class HoldItem(val orderId: String, val event: EventUi, val secondsLeft: Int)

public sealed interface SearchIntent {
    public data class KindSelected(val kind: TicketKindUi) : SearchIntent
    public data class FilmClicked(val filmId: String) : SearchIntent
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
