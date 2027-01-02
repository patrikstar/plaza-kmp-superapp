package io.github.patrikstar.plaza.server.tickets

import io.github.patrikstar.plaza.feature.tickets.contract.EventKinds
import io.github.patrikstar.plaza.feature.tickets.contract.FilmsResponse
import io.github.patrikstar.plaza.feature.tickets.contract.ShowingsResponse
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsRules
import io.github.patrikstar.plaza.server.common.invalid
import io.github.patrikstar.plaza.server.common.notFound
import io.github.patrikstar.plaza.server.common.validationFailed
import io.github.patrikstar.plaza.shared.kernel.Currency
import java.time.Clock
import java.time.ZoneId
import java.util.UUID

/** What is on at our only cinema (ADR-056, Amendment 1). */
internal class FilmsService(
    private val store: TicketsStore,
    private val sales: EventSales,
    private val clock: Clock,
) {
    suspend fun films(): FilmsResponse =
        FilmsResponse(store.transaction { films() }.map { it.toResponse() }, CINEMA_TIME_ZONE.id)

    /** A showing gets its seats, prices and visitors when somebody asks for that day of the film first. */
    suspend fun showings(filmId: String, day: String): ShowingsResponse = store.transaction {
        if (films().none { it.id == filmId }) throw notFound("This film")
        val date = parseDay(day)?.takeIf { clock.isOnSale(it, CINEMA_TIME_ZONE, TicketsRules.CINEMA_DAYS - 1) }
            ?: throw validationFailed(listOfNotNull(invalid("on") { true }))

        val showings = showings(filmId)
        val starts = showings.associateWith { date.momentOf(it.startsAt, CINEMA_TIME_ZONE) }
        starts.filterValues { it > clock.millis() }.forEach { (showing, startsAt) ->
            val event = EventRecord(
                id = UUID.randomUUID(),
                kind = EventKinds.FILM,
                title = showing.film.title,
                startsAt = startsAt,
                timeZone = CINEMA_TIME_ZONE,
                planId = Plans.ofHall(showing.hall).drawing.id,
                currency = Currency.UAH,
                showing = showing,
            )
            with(sales) { open(event, showing.priceMinor) }
        }
        val events = showingEvents(showings.map { it.id }, starts.values).filter { it.startsAt > clock.millis() }
        ShowingsResponse(with(sales) { offers(events) })
    }

    private companion object {
        val CINEMA_TIME_ZONE: ZoneId = ZoneId.of("Europe/Kyiv")
    }
}
