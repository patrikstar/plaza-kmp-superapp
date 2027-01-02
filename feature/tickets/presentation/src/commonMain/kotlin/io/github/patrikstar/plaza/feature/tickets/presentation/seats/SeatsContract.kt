package io.github.patrikstar.plaza.feature.tickets.presentation.seats

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.tickets.presentation.EventUi
import io.github.patrikstar.plaza.feature.tickets.presentation.SeatClassUi

/**
 * @property sections such as the carriages of a train; a hall is one.
 * @property section the one that is shown.
 * @property isList the same seats as a list: a drawing says nothing to a screen reader.
 * @property chosen in all sections, in the order of the plan.
 * @property total of the chosen ones, formatted; `null` while there are none.
 */
public data class SeatsUiState(
    val isLoading: Boolean = true,
    val event: EventUi? = null,
    val sections: List<SectionItem> = emptyList(),
    val section: SectionPlanUi? = null,
    val isList: Boolean = false,
    val chosen: List<ChosenSeat> = emptyList(),
    val total: String? = null,
)

/** @property name such as the number of a carriage. @property free how many seats are left in it. */
public data class SectionItem(val id: String, val name: String, val free: Int)

/** A drawing in units of its own, [width] × [height]. @property classes that it has, the cheapest first. */
public data class SectionPlanUi(
    val id: String,
    val name: String,
    val width: Int,
    val height: Int,
    val seats: List<SeatUi>,
    val shapes: List<ShapeUi>,
    val classes: List<ClassPriceUi>,
)

/** @property price formatted. @property row in a hall; the number is unique only in it. */
public data class SeatUi(
    val id: String,
    val number: String,
    val seatClass: SeatClassUi,
    val price: String,
    val status: SeatStatusUi,
    val area: AreaUi,
    val row: String? = null,
)

/** [Taken]: by somebody else. */
public enum class SeatStatusUi { Free, Taken, Chosen }

public data class ShapeUi(val kind: ShapeKindUi, val area: AreaUi)

public enum class ShapeKindUi { Table, Wall, Screen }

public data class AreaUi(val x: Int, val y: Int, val width: Int, val height: Int)

public data class ClassPriceUi(val seatClass: SeatClassUi, val price: String)

public data class ChosenSeat(val id: String, val section: String, val number: String, val row: String? = null)

public sealed interface SeatsIntent {
    public data class SectionSelected(val sectionId: String) : SeatsIntent
    public data class ListToggled(val isList: Boolean) : SeatsIntent

    /** Chooses a seat, or gives it up. */
    public data class SeatClicked(val seatId: String) : SeatsIntent
    public data object ContinueClicked : SeatsIntent
    public data object BackClicked : SeatsIntent
}

public sealed interface SeatsEffect {
    /** Somebody was faster; the other chosen seats stay. */
    public data class SeatsGone(val seats: List<ChosenSeat>) : SeatsEffect

    /** One order has no more than [max]. */
    public data class TooManySeats(val max: Int) : SeatsEffect
}

public sealed interface SeatsDialog : ScreenDialog.FeatureDialog {
    /** It is too late to buy. */
    public data object EventStarted : SeatsDialog
}
