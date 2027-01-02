package io.github.patrikstar.plaza.feature.tickets.presentation.film

import io.github.patrikstar.plaza.feature.tickets.presentation.DayItem
import io.github.patrikstar.plaza.feature.tickets.presentation.FilmUi
import io.github.patrikstar.plaza.feature.tickets.presentation.WallTimeUi

/**
 * @property film known from the list, so it is there at once.
 * @property days there are showings on, today first.
 * @property isLoading the showings of the chosen day.
 * @property showings the first to begin first.
 */
public data class FilmUiState(
    val film: FilmUi? = null,
    val days: List<DayItem> = emptyList(),
    val epochDay: Long? = null,
    val isLoading: Boolean = true,
    val showings: List<ShowingItem> = emptyList(),
)

/** @property price of the cheapest free seat, formatted; `null` when it is sold out. @property free how many seats are left. */
public data class ShowingItem(
    val eventId: String,
    val startsAt: WallTimeUi,
    val endsAt: WallTimeUi?,
    val hall: String,
    val price: String?,
    val free: Int,
)

public sealed interface FilmIntent {
    public data class DaySelected(val epochDay: Long) : FilmIntent
    public data class ShowingClicked(val eventId: String) : FilmIntent
    public data object BackClicked : FilmIntent
}

public sealed interface FilmEffect
