package io.github.patrikstar.plaza.server.tickets

import io.github.patrikstar.plaza.feature.tickets.contract.ClassOfferResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OfferResponse
import io.github.patrikstar.plaza.feature.tickets.contract.SeatClasses
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeParseException

/** Puts events of every kind on sale, and says what is left of them. */
internal class EventSales(private val passengers: SimulatedPassengers) {

    /** Does nothing when it is on sale already. @param ordinaryMinor the other classes are counted from it. */
    fun TicketsRecords.open(event: EventRecord, ordinaryMinor: Long) {
        if (!addEvent(event)) return
        val plan = Plans.get(event.planId)
        addPrices(event.id, plan.seatClasses.associateWith { priceOf(it, ordinaryMinor) })
        seatSimulated(event.id, passengers.of(plan))
    }

    fun TicketsRecords.offers(events: List<EventRecord>): List<OfferResponse> {
        val ids = events.map { it.id }
        val prices = prices(ids)
        val taken = takenSeats(ids)
        return events.map {
            OfferResponse(it.toResponse(), classes(it, prices.getValue(it.id), taken[it.id].orEmpty()))
        }
    }

    private fun classes(event: EventRecord, prices: Map<String, Long>, taken: List<String>): List<ClassOfferResponse> {
        val free = (Plans.get(event.planId).seats - taken.toSet()).values.groupingBy { it.seatClass }.eachCount()
        return prices.map { (seatClass, price) ->
            ClassOfferResponse(seatClass, price, event.currency.code, free[seatClass] ?: 0)
        }.sortedBy { it.priceMinor }
    }
}

/** In whole hryvnias. */
private fun priceOf(seatClass: String, ordinaryMinor: Long): Long {
    val percent = when (seatClass) {
        SeatClasses.FIRST -> 160
        SeatClasses.COMFORT -> 150
        SeatClasses.UPPER_BERTH -> 85
        else -> 100
    }
    return ordinaryMinor * percent / (100 * MINOR_IN_MAJOR) * MINOR_IN_MAJOR
}

/** From today on, [daysAhead] days at most, by the calendar in [timeZone]. */
internal fun Clock.isOnSale(day: LocalDate, timeZone: ZoneId, daysAhead: Int): Boolean {
    val today = LocalDate.ofInstant(instant(), timeZone)
    return day in today..today.plusDays(daysAhead.toLong())
}

/** In epoch milliseconds. */
internal fun LocalDate.momentOf(time: LocalTime, timeZone: ZoneId): Long =
    atTime(time).atZone(timeZone).toInstant().toEpochMilli()

/** `null` for what is no date. */
internal fun parseDay(day: String): LocalDate? = try {
    LocalDate.parse(day)
} catch (_: DateTimeParseException) {
    null
}

private const val MINOR_IN_MAJOR = 100
