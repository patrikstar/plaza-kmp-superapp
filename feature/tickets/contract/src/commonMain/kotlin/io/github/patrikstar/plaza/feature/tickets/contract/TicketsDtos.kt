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

/** @property timeZone the IANA id of where the cinema is. */
@Serializable
public data class FilmsResponse(val films: List<FilmResponse>, val timeZone: String)

/**
 * A film that is on.
 *
 * @property title in English, like [description].
 * @property localTitles by language, ISO 639, like [localDescriptions].
 * @property genre one of [FilmGenres].
 * @property minAge in years; `0` is for everybody.
 */
@Serializable
public data class FilmResponse(
    val id: String,
    val title: String,
    val localTitles: Map<String, String>,
    val description: String,
    val localDescriptions: Map<String, String>,
    val genre: String,
    val minutes: Int,
    val minAge: Int,
    val poster: PosterResponse,
)

/**
 * The app draws the poster.
 *
 * @property motif one of [PosterMotifs]; without one the app knows, only the colors are left.
 * @property topColor `#RRGGBB`, like [bottomColor].
 */
@Serializable
public data class PosterResponse(val motif: String, val topColor: String, val bottomColor: String)

/** @property showings the first to begin first. */
@Serializable
public data class ShowingsResponse(val showings: List<OfferResponse>)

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
 * What a ticket is for: a train on one day or a showing of a film, later also a concert.
 *
 * @property kind one of [EventKinds].
 * @property startsAt epoch milliseconds, like every moment here.
 * @property timeZone the IANA id of where it begins.
 * @property planId its [PlanResponse].
 * @property train set for [EventKinds.TRAIN].
 * @property film set for [EventKinds.FILM].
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
    val film: ShowingResponse? = null,
)

/** @property from a city's id, like [to]. */
@Serializable
public data class TrainResponse(val number: String, val from: String, val to: String, val arrivesAt: Long)

/**
 * A film in a hall.
 *
 * @property localTitles by language: a ticket is readable when the film is no longer on.
 * @property hall its number.
 */
@Serializable
public data class ShowingResponse(
    val filmId: String,
    val localTitles: Map<String, String>,
    val hall: String,
    val endsAt: Long,
)

/**
 * Where the seats are.
 *
 * @property sections in order, such as the carriages of a train; a hall is one.
 * @property layouts what the sections look like: many share one.
 */
@Serializable
public data class PlanResponse(
    val id: String,
    val sections: List<SectionResponse>,
    val layouts: List<LayoutResponse>,
)

/** @property name what is written on it, such as the number of a carriage or a hall. */
@Serializable
public data class SectionResponse(val id: String, val name: String, val layoutId: String) {
    /** The id of a seat in the whole plan, as in [HoldRequest.seatIds] and [TakenSeatsResponse.seatIds]. */
    public fun seatId(seat: SeatResponse): String =
        listOfNotNull(id, seat.row, seat.number).joinToString("-")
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
 * @property number unique in its [row], or in its section when there are no rows.
 * @property seatClass one of [SeatClasses].
 * @property row its number, in a hall.
 */
@Serializable
public data class SeatResponse(
    val number: String,
    val seatClass: String,
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val row: String? = null,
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
 * @property row of the seat, in a hall.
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
    val row: String? = null,
)

/** Values of an event's `kind`. */
public object EventKinds {
    public const val TRAIN: String = "train"
    public const val FILM: String = "film"
}

/** Values of a film's `genre`. */
public object FilmGenres {
    public const val ADVENTURE: String = "adventure"
    public const val COMEDY: String = "comedy"
    public const val DRAMA: String = "drama"
    public const val FAMILY: String = "family"
    public const val HORROR: String = "horror"
    public const val MYSTERY: String = "mystery"
    public const val SCIENCE_FICTION: String = "science_fiction"
    public const val THRILLER: String = "thriller"
}

/** Values of a poster's `motif`. */
public object PosterMotifs {
    public const val BALLOON: String = "balloon"
    public const val CITY: String = "city"
    public const val CLOCK: String = "clock"
    public const val FOREST: String = "forest"
    public const val LIGHTHOUSE: String = "lighthouse"
    public const val MASK: String = "mask"
    public const val MOUNTAINS: String = "mountains"
    public const val PLANET: String = "planet"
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

    /** An ordinary seat in a hall. */
    public const val STANDARD: String = "standard"

    /** In the last rows of a hall. */
    public const val COMFORT: String = "comfort"
}

/** Values of a shape's `kind`. */
public object ShapeKinds {
    public const val TABLE: String = "table"
    public const val WALL: String = "wall"

    /** Everybody in the hall looks at it. */
    public const val SCREEN: String = "screen"
}
