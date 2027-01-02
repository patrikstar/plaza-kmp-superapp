package io.github.patrikstar.plaza.server.tickets

import io.github.patrikstar.plaza.feature.tickets.contract.CitiesResponse
import io.github.patrikstar.plaza.feature.tickets.contract.CityResponse
import io.github.patrikstar.plaza.feature.tickets.contract.EventKinds
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsRules
import io.github.patrikstar.plaza.feature.tickets.contract.TrainsResponse
import io.github.patrikstar.plaza.server.common.invalid
import io.github.patrikstar.plaza.server.common.validationFailed
import io.github.patrikstar.plaza.shared.kernel.Currency
import java.time.Clock
import java.util.UUID

/** Where trains go, and when. */
internal class TrainsService(
    private val store: TicketsStore,
    private val sales: EventSales,
    private val clock: Clock,
) {
    suspend fun cities(): CitiesResponse = CitiesResponse(
        store.transaction {
            cities()
        }.map { CityResponse(it.id, it.name, ukrainian(it.ukrainianName), it.timeZone.id) },
    )

    /** A train gets its seats, prices and passengers when somebody searches for it first. */
    suspend fun trains(from: String, to: String, day: String): TrainsResponse = store.transaction {
        val cities = cities().associateBy { it.id }
        val start = cities[from]
        val end = cities[to]
        val date = parseDay(day)
        val errors = listOfNotNull(
            invalid("from") { start == null },
            invalid("to") { end == null || to == from },
            invalid("on") {
                date == null || (start != null && !clock.isOnSale(date, start.timeZone, TicketsRules.DAYS_AHEAD))
            },
        )
        if (errors.isNotEmpty() || start == null || end == null || date == null) throw validationFailed(errors)

        val timetable = timetable(from, to)
        val departures = timetable.associateWith { date.momentOf(it.departsAt, start.timeZone) }
        departures.filterValues { it > clock.millis() }.forEach { (train, startsAt) ->
            val event = EventRecord(
                id = UUID.randomUUID(),
                kind = EventKinds.TRAIN,
                title = "Train ${train.number} ${start.name} – ${end.name}",
                startsAt = startsAt,
                timeZone = start.timeZone,
                planId = train.planId,
                currency = Currency.UAH,
                train = train,
            )
            with(sales) { open(event, train.priceMinor) }
        }
        val events = trainEvents(timetable.map { it.number }, departures.values).filter { it.startsAt > clock.millis() }
        TrainsResponse(with(sales) { offers(events) })
    }
}
