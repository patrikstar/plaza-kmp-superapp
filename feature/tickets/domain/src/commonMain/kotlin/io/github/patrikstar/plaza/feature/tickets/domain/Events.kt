package io.github.patrikstar.plaza.feature.tickets.domain

import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

/**
 * Where trains go.
 *
 * @property name in English.
 * @property localNames by language, ISO 639.
 */
public data class City(
    val id: String,
    val name: String,
    val localNames: Map<String, String>,
    val timeZone: TimeZone,
)

/**
 * What a ticket is for (ADR-056): a train on one day or a showing of a film, later also a concert.
 *
 * @property timeZone where it begins: a ticket has the time of the clock on the wall there.
 * @property train `null` for another kind, like [film]; both are for one that only a newer app knows.
 */
public data class TicketEvent(
    val id: String,
    val title: String,
    val startsAt: Instant,
    val timeZone: TimeZone,
    val planId: String,
    val train: TrainTrip? = null,
    val film: FilmShowing? = null,
) {
    /** A ticket is needed until then. */
    val endsAt: Instant get() = train?.arrivesAt ?: film?.endsAt ?: startsAt
}

public data class TrainTrip(val number: String, val from: City, val to: City, val arrivesAt: Instant)

/** [Other] is one of a newer server. */
public enum class SeatClass { First, Second, LowerBerth, UpperBerth, Standard, Comfort, Other }

/** An event with what is left of it. @property classes the cheapest first, also those that are sold out. */
public data class Offer(val event: TicketEvent, val classes: List<ClassOffer>)

public data class ClassOffer(val seatClass: SeatClass, val price: Money, val free: Int)
