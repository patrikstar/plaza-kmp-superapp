package io.github.patrikstar.plaza.server.tickets

import io.github.patrikstar.plaza.feature.tickets.contract.CitiesResponse
import io.github.patrikstar.plaza.feature.tickets.contract.CityResponse
import io.github.patrikstar.plaza.feature.tickets.contract.ClassOfferResponse
import io.github.patrikstar.plaza.feature.tickets.contract.EventKinds
import io.github.patrikstar.plaza.feature.tickets.contract.OfferResponse
import io.github.patrikstar.plaza.feature.tickets.contract.PlanResponse
import io.github.patrikstar.plaza.feature.tickets.contract.SeatClasses
import io.github.patrikstar.plaza.feature.tickets.contract.TakenSeatsResponse
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsRules
import io.github.patrikstar.plaza.feature.tickets.contract.TrainsResponse
import io.github.patrikstar.plaza.server.common.invalid
import io.github.patrikstar.plaza.server.common.notFound
import io.github.patrikstar.plaza.server.common.uuid
import io.github.patrikstar.plaza.server.common.validationFailed
import io.github.patrikstar.plaza.shared.kernel.Currency
import java.time.Clock
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.UUID

/** What can be bought, and which seats are left. */
internal class TrainsService(
    private val store: TicketsStore,
    private val passengers: SimulatedPassengers,
    private val news: SeatNews,
    private val clock: Clock,
) {
    suspend fun cities(): CitiesResponse = CitiesResponse(
        store.transaction { cities() }.map {
            CityResponse(it.id, it.name, mapOf("uk" to it.ukrainianName), it.timeZone.id)
        },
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
            invalid("on") { date == null || (start != null && !isOnSale(date, start)) },
        )
        if (errors.isNotEmpty() || start == null || end == null || date == null) throw validationFailed(errors)

        val timetable = timetable(from, to)
        val departures = timetable.associateWith { train ->
            date.atTime(train.departsAt).atZone(start.timeZone).toInstant().toEpochMilli()
        }
        departures.filterValues { it > clock.millis() }.forEach { (train, startsAt) ->
            addTrain(train, startsAt, start, end)
        }
        val events = trainEvents(timetable.map { it.number }, departures.values).filter { it.startsAt > clock.millis() }
        val ids = events.map { it.id }
        val prices = prices(ids)
        val taken = takenSeats(ids)
        TrainsResponse(
            events.map { OfferResponse(it.toResponse(), offers(it, prices.getValue(it.id), taken[it.id].orEmpty())) },
        )
    }

    fun plan(id: String): PlanResponse = (Plans.find(id) ?: throw notFound("This plan")).drawing

    suspend fun takenSeats(userId: UUID, eventId: String): TakenSeatsResponse {
        val id = uuid(eventId)
        if (store.transaction { event(id) } == null) throw notFound("This event")
        // Before reading: a change in between is told about, and not missed.
        news.watch(id, userId)
        return TakenSeatsResponse(store.transaction { takenSeats(id) })
    }

    private fun isOnSale(date: LocalDate, city: CityRecord): Boolean {
        val today = LocalDate.ofInstant(clock.instant(), city.timeZone)
        return date in today..today.plusDays(TicketsRules.DAYS_AHEAD.toLong())
    }

    private fun TicketsRecords.addTrain(train: TrainRecord, startsAt: Long, from: CityRecord, to: CityRecord) {
        val event = EventRecord(
            id = UUID.randomUUID(),
            kind = EventKinds.TRAIN,
            title = "Train ${train.number} ${from.name} – ${to.name}",
            startsAt = startsAt,
            timeZone = from.timeZone,
            planId = train.planId,
            currency = Currency.UAH,
            train = train,
        )
        if (!addEvent(event)) return
        val plan = Plans.get(train.planId)
        addPrices(event.id, plan.seatClasses.associateWith { priceOf(it, train.priceMinor) })
        seatSimulated(event.id, passengers.of(plan))
    }

    private fun offers(event: EventRecord, prices: Map<String, Long>, taken: List<String>): List<ClassOfferResponse> {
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
        SeatClasses.UPPER_BERTH -> 85
        else -> 100
    }
    return ordinaryMinor * percent / (100 * MINOR_IN_MAJOR) * MINOR_IN_MAJOR
}

private fun parseDay(day: String): LocalDate? = try {
    LocalDate.parse(day)
} catch (_: DateTimeParseException) {
    null
}

private const val MINOR_IN_MAJOR = 100
