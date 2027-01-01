package io.github.patrikstar.plaza.feature.tickets.presentation.trains

import io.github.patrikstar.plaza.core.presentation.format.DateUi
import io.github.patrikstar.plaza.feature.tickets.presentation.CityUi
import io.github.patrikstar.plaza.feature.tickets.presentation.EventUi
import io.github.patrikstar.plaza.feature.tickets.presentation.SeatClassUi

/** @property trains the first to leave first. */
public data class TrainsUiState(
    val date: DateUi,
    val isLoading: Boolean = true,
    val from: CityUi? = null,
    val to: CityUi? = null,
    val trains: List<TrainItem> = emptyList(),
) {
    val isEmpty: Boolean get() = !isLoading && trains.isEmpty()
}

/** @property classes the cheapest first. */
public data class TrainItem(val eventId: String, val event: EventUi, val classes: List<ClassItem>) {
    val isSoldOut: Boolean get() = classes.all { it.free == 0 }
}

/** @property price formatted. @property free how many seats are left. */
public data class ClassItem(val seatClass: SeatClassUi, val price: String, val free: Int)

public sealed interface TrainsIntent {
    public data class TrainClicked(val eventId: String) : TrainsIntent
    public data object BackClicked : TrainsIntent
}

public sealed interface TrainsEffect
