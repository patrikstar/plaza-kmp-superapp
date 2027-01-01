package io.github.patrikstar.plaza.feature.tickets.contract

import kotlinx.serialization.Serializable

/** @property cities by name. */
@Serializable
public data class CitiesResponse(val cities: List<CityResponse>)

/**
 * @property name in English.
 * @property localNames by language, ISO 639.
 * @property timeZone an IANA id: trains leave and arrive by the clock on the wall.
 */
@Serializable
public data class CityResponse(
    val id: String,
    val name: String,
    val localNames: Map<String, String>,
    val timeZone: String,
)

/** @property trains the first to leave first. */
@Serializable
public data class TrainsResponse(val trains: List<OfferResponse>)

/**
 * Something one can buy tickets for.
 *
 * @property classes the cheapest first, also those that are sold out.
 */
@Serializable
public data class OfferResponse(val event: EventResponse, val classes: List<ClassOfferResponse>)

/**
 * @property seatClass one of [SeatClasses].
 * @property free how many seats are left.
 */
@Serializable
public data class ClassOfferResponse(
    val seatClass: String,
    val priceMinor: Long,
    val currency: String,
    val free: Int,
)

/**
 * What a ticket is for: a train on one day, later also a showing of a film or a concert.
 *
 * @property kind one of [EventKinds].
 * @property startsAt epoch milliseconds, like every moment here.
 * @property timeZone the IANA id of where it begins.
 * @property planId its [PlanResponse].
 * @property train set for [EventKinds.TRAIN].
 */
@Serializable
public data class EventResponse(
    val id: String,
    val kind: String,
    val title: String,
    val startsAt: Long,
    val timeZone: String,
    val planId: String,
    val train: TrainResponse? = null,
)

/** @property from a city's id, like [to]. */
@Serializable
public data class TrainResponse(val number: String, val from: String, val to: String, val arrivesAt: Long)

/**
 * Where the seats are.
 *
 * @property sections in order, such as the carriages of a train.
 * @property layouts what the sections look like: many share one.
 */
@Serializable
public data class PlanResponse(
    val id: String,
    val sections: List<SectionResponse>,
    val layouts: List<LayoutResponse>,
)

/** @property name what is written on it, such as the number of a carriage. */
@Serializable
public data class SectionResponse(val id: String, val name: String, val layoutId: String) {
    /** The id of a seat in the whole plan, as in [HoldRequest.seatIds] and [TakenSeatsResponse.seatIds]. */
    public fun seatId(seat: SeatResponse): String = "$id-${seat.number}"
}

/** A drawing in units of its own: [width] × [height] is all of it, with the beginning at the top left. */
@Serializable
public data class LayoutResponse(
    val id: String,
    val width: Int,
    val height: Int,
    val seats: List<SeatResponse>,
    val shapes: List<ShapeResponse>,
)

/**
 * @property number unique in its section.
 * @property seatClass one of [SeatClasses].
 */
@Serializable
public data class SeatResponse(
    val number: String,
    val seatClass: String,
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
)

/** @property kind one of [ShapeKinds]; one the app doesn't know can be left out. */
@Serializable
public data class ShapeResponse(val kind: String, val x: Int, val y: Int, val width: Int, val height: Int)

/** @property seatIds taken by anybody, me included. */
@Serializable
public data class TakenSeatsResponse(val seatIds: List<String>)

/** @property seatIds 1 to [TicketsRules.MAX_SEATS] of them. */
@Serializable
public data class HoldRequest(val eventId: String, val seatIds: List<String>)

/** @property cardId mine, and its account is in the order's currency. */
@Serializable
public data class PayRequest(val cardId: String)

/** @property orders the last to begin first. */
@Serializable
public data class OrdersResponse(val orders: List<OrderResponse>)

/**
 * @property status one of [OrderStatuses].
 * @property secondsLeft to pay, for [OrderStatuses.HELD]: the phone's clock may be wrong, so this is no moment.
 */
@Serializable
public data class OrderResponse(
    val id: String,
    val event: EventResponse,
    val status: String,
    val tickets: List<TicketResponse>,
    val totalMinor: Long,
    val currency: String,
    val secondsLeft: Long? = null,
)

/**
 * @property section the name of the section, such as the number of a carriage.
 * @property number of the seat.
 * @property code what the QR code says after [TicketsRules.CODE_PREFIX]; only while the order is [OrderStatuses.PAID].
 */
@Serializable
public data class TicketResponse(
    val seatId: String,
    val section: String,
    val number: String,
    val seatClass: String,
    val priceMinor: Long,
    val code: String? = null,
)

/** Values of an event's `kind`. */
public object EventKinds {
    public const val TRAIN: String = "train"
}

/** Values of an order's `status`. */
public object OrderStatuses {
    public const val HELD: String = "held"
    public const val PAID: String = "paid"
    public const val REFUNDED: String = "refunded"
}

/** Values of `seatClass`. */
public object SeatClasses {
    public const val FIRST: String = "first"
    public const val SECOND: String = "second"
    public const val LOWER_BERTH: String = "lower_berth"
    public const val UPPER_BERTH: String = "upper_berth"
}

/** Values of a shape's `kind`. */
public object ShapeKinds {
    public const val TABLE: String = "table"
    public const val WALL: String = "wall"
}
