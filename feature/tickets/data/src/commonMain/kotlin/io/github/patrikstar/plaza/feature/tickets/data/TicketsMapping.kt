package io.github.patrikstar.plaza.feature.tickets.data

import io.github.patrikstar.plaza.feature.tickets.contract.CityResponse
import io.github.patrikstar.plaza.feature.tickets.contract.EventResponse
import io.github.patrikstar.plaza.feature.tickets.contract.FilmGenres
import io.github.patrikstar.plaza.feature.tickets.contract.FilmResponse
import io.github.patrikstar.plaza.feature.tickets.contract.FilmsResponse
import io.github.patrikstar.plaza.feature.tickets.contract.LayoutResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OfferResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OrderResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OrderStatuses
import io.github.patrikstar.plaza.feature.tickets.contract.PlanResponse
import io.github.patrikstar.plaza.feature.tickets.contract.PosterMotifs
import io.github.patrikstar.plaza.feature.tickets.contract.SeatClasses
import io.github.patrikstar.plaza.feature.tickets.contract.SectionResponse
import io.github.patrikstar.plaza.feature.tickets.contract.ShapeKinds
import io.github.patrikstar.plaza.feature.tickets.contract.ShapeResponse
import io.github.patrikstar.plaza.feature.tickets.contract.ShowingResponse
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsRules
import io.github.patrikstar.plaza.feature.tickets.contract.TrainResponse
import io.github.patrikstar.plaza.feature.tickets.database.CityEntity
import io.github.patrikstar.plaza.feature.tickets.database.FilmColumns
import io.github.patrikstar.plaza.feature.tickets.database.OrderWithTickets
import io.github.patrikstar.plaza.feature.tickets.database.TicketEntity
import io.github.patrikstar.plaza.feature.tickets.database.TicketOrderEntity
import io.github.patrikstar.plaza.feature.tickets.database.TrainColumns
import io.github.patrikstar.plaza.feature.tickets.domain.City
import io.github.patrikstar.plaza.feature.tickets.domain.ClassOffer
import io.github.patrikstar.plaza.feature.tickets.domain.Film
import io.github.patrikstar.plaza.feature.tickets.domain.FilmGenre
import io.github.patrikstar.plaza.feature.tickets.domain.FilmShowing
import io.github.patrikstar.plaza.feature.tickets.domain.Offer
import io.github.patrikstar.plaza.feature.tickets.domain.OrderId
import io.github.patrikstar.plaza.feature.tickets.domain.OrderStatus
import io.github.patrikstar.plaza.feature.tickets.domain.PlanArea
import io.github.patrikstar.plaza.feature.tickets.domain.PlanSeat
import io.github.patrikstar.plaza.feature.tickets.domain.PlanSection
import io.github.patrikstar.plaza.feature.tickets.domain.PlanShape
import io.github.patrikstar.plaza.feature.tickets.domain.PlanShapeKind
import io.github.patrikstar.plaza.feature.tickets.domain.Poster
import io.github.patrikstar.plaza.feature.tickets.domain.PosterMotif
import io.github.patrikstar.plaza.feature.tickets.domain.SeatClass
import io.github.patrikstar.plaza.feature.tickets.domain.SeatPlan
import io.github.patrikstar.plaza.feature.tickets.domain.Ticket
import io.github.patrikstar.plaza.feature.tickets.domain.TicketEvent
import io.github.patrikstar.plaza.feature.tickets.domain.TicketOrder
import io.github.patrikstar.plaza.feature.tickets.domain.TrainTrip
import io.github.patrikstar.plaza.shared.kernel.Money
import io.github.patrikstar.plaza.shared.kernel.bankCurrency
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

internal fun CityResponse.toEntity() =
    CityEntity(id, name, encodeNames(localNames), timeZone)

internal fun CityEntity.toDomain() =
    City(id, name, decodeNames(localNames), TimeZoneContext.System.get(timeZone))

/** By language. */
private fun encodeNames(names: Map<String, String>): String = Json.encodeToString(namesSerializer, names)

private fun decodeNames(json: String): Map<String, String> = Json.decodeFromString(namesSerializer, json)

private val namesSerializer = MapSerializer(String.serializer(), String.serializer())

/** Cities by their ids. One that isn't loaded yet is called by its id. */
internal class KnownCities(cities: List<City>) {
    private val byId = cities.associateBy { it.id }

    fun get(id: String): City = byId[id] ?: City(id, name = id, localNames = emptyMap(), timeZone = TimeZone.UTC)
}

internal fun FilmsResponse.toDomain(): List<Film> {
    val cinemaTimeZone = TimeZoneContext.System.get(timeZone)
    return films.map { it.toDomain(cinemaTimeZone) }
}

private fun FilmResponse.toDomain(timeZone: TimeZone) = Film(
    id = id,
    title = title,
    localTitles = localTitles,
    description = description,
    localDescriptions = localDescriptions,
    genre = when (genre) {
        FilmGenres.ADVENTURE -> FilmGenre.Adventure
        FilmGenres.COMEDY -> FilmGenre.Comedy
        FilmGenres.DRAMA -> FilmGenre.Drama
        FilmGenres.FAMILY -> FilmGenre.Family
        FilmGenres.HORROR -> FilmGenre.Horror
        FilmGenres.MYSTERY -> FilmGenre.Mystery
        FilmGenres.SCIENCE_FICTION -> FilmGenre.ScienceFiction
        FilmGenres.THRILLER -> FilmGenre.Thriller
        else -> FilmGenre.Other
    },
    minutes = minutes,
    minAge = minAge,
    poster = Poster(motifOf(poster.motif), rgb(poster.topColor), rgb(poster.bottomColor)),
    timeZone = timeZone,
)

private fun motifOf(key: String): PosterMotif = when (key) {
    PosterMotifs.BALLOON -> PosterMotif.Balloon
    PosterMotifs.CITY -> PosterMotif.City
    PosterMotifs.CLOCK -> PosterMotif.Clock
    PosterMotifs.FOREST -> PosterMotif.Forest
    PosterMotifs.LIGHTHOUSE -> PosterMotif.Lighthouse
    PosterMotifs.MASK -> PosterMotif.Mask
    PosterMotifs.MOUNTAINS -> PosterMotif.Mountains
    PosterMotifs.PLANET -> PosterMotif.Planet
    else -> PosterMotif.None
}

/** From `#RRGGBB`. */
private fun rgb(color: String): Int = color.removePrefix("#").toInt(radix = 16)

internal fun OfferResponse.toDomain(cities: KnownCities) = Offer(
    event = event.toDomain(cities),
    classes = classes.map { ClassOffer(seatClassOf(it.seatClass), money(it.priceMinor, it.currency), it.free) },
)

internal fun EventResponse.toDomain(cities: KnownCities) = TicketEvent(
    id = id,
    title = title,
    startsAt = Instant.fromEpochMilliseconds(startsAt),
    timeZone = TimeZoneContext.System.get(timeZone),
    planId = planId,
    train = train?.toColumns()?.toDomain(cities),
    film = film?.toColumns()?.toDomain(),
)

internal fun PlanResponse.toDomain(): SeatPlan {
    val layoutsById = layouts.associateBy { it.id }
    return SeatPlan(sections.map { it.toDomain(layoutsById.getValue(it.layoutId)) })
}

private fun SectionResponse.toDomain(layout: LayoutResponse) = PlanSection(
    id = id,
    name = name,
    width = layout.width,
    height = layout.height,
    seats = layout.seats.map {
        PlanSeat(seatId(it), it.number, seatClassOf(it.seatClass), PlanArea(it.x, it.y, it.width, it.height), it.row)
    },
    shapes = layout.shapes.mapNotNull { it.toDomain() },
)

/** `null` for a kind of a newer server: the seats are what matters. */
private fun ShapeResponse.toDomain(): PlanShape? {
    val shape = when (kind) {
        ShapeKinds.TABLE -> PlanShapeKind.Table
        ShapeKinds.WALL -> PlanShapeKind.Wall
        ShapeKinds.SCREEN -> PlanShapeKind.Screen
        else -> return null
    }
    return PlanShape(shape, PlanArea(x, y, width, height))
}

internal fun OrderResponse.toEntity() = TicketOrderEntity(
    id = id,
    status = status,
    eventId = event.id,
    title = event.title,
    startsAt = event.startsAt,
    timeZone = event.timeZone,
    planId = event.planId,
    train = event.train?.toColumns(),
    film = event.film?.toColumns(),
    totalMinor = totalMinor,
    currencyCode = currency,
)

private fun TrainResponse.toColumns() =
    TrainColumns(number = number, fromCity = from, toCity = to, arrivesAt = arrivesAt)

private fun ShowingResponse.toColumns() =
    FilmColumns(id = filmId, localTitles = encodeNames(localTitles), hall = hall, endsAt = endsAt)

internal fun OrderResponse.ticketEntities(): List<TicketEntity> = tickets.mapIndexed { index, ticket ->
    TicketEntity(
        orderId = id,
        seatId = ticket.seatId,
        position = index,
        section = ticket.section,
        number = ticket.number,
        seatClass = ticket.seatClass,
        priceMinor = ticket.priceMinor,
        code = ticket.code,
        row = ticket.row,
    )
}

/** `null` for a status of a newer server. */
internal fun OrderWithTickets.toDomain(cities: KnownCities): TicketOrder? = TicketOrder(
    id = OrderId(order.id),
    event = TicketEvent(
        id = order.eventId,
        title = order.title,
        startsAt = Instant.fromEpochMilliseconds(order.startsAt),
        timeZone = TimeZoneContext.System.get(order.timeZone),
        planId = order.planId,
        train = order.train?.toDomain(cities),
        film = order.film?.toDomain(),
    ),
    status = when (order.status) {
        OrderStatuses.HELD -> OrderStatus.Held
        OrderStatuses.PAID -> OrderStatus.Paid
        OrderStatuses.REFUNDED -> OrderStatus.Refunded
        else -> return null
    },
    tickets = tickets.sortedBy { it.position }.map {
        Ticket(
            seatId = it.seatId,
            section = it.section,
            number = it.number,
            seatClass = seatClassOf(it.seatClass),
            price = money(it.priceMinor, order.currencyCode),
            qrText = it.code?.let { code -> TicketsRules.CODE_PREFIX + code },
            row = it.row,
        )
    },
    total = money(order.totalMinor, order.currencyCode),
)

private fun TrainColumns.toDomain(cities: KnownCities) =
    TrainTrip(number, cities.get(fromCity), cities.get(toCity), Instant.fromEpochMilliseconds(arrivesAt))

private fun FilmColumns.toDomain() =
    FilmShowing(id, decodeNames(localTitles), hall, Instant.fromEpochMilliseconds(endsAt))

private fun seatClassOf(key: String): SeatClass = when (key) {
    SeatClasses.FIRST -> SeatClass.First
    SeatClasses.SECOND -> SeatClass.Second
    SeatClasses.LOWER_BERTH -> SeatClass.LowerBerth
    SeatClasses.UPPER_BERTH -> SeatClass.UpperBerth
    SeatClasses.STANDARD -> SeatClass.Standard
    SeatClasses.COMFORT -> SeatClass.Comfort
    else -> SeatClass.Other
}

private fun money(minor: Long, currencyCode: String): Money = Money(minor, bankCurrency(currencyCode))
