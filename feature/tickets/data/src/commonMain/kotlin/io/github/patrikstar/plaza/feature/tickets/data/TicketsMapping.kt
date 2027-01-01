package io.github.patrikstar.plaza.feature.tickets.data

import io.github.patrikstar.plaza.feature.tickets.contract.CityResponse
import io.github.patrikstar.plaza.feature.tickets.contract.EventResponse
import io.github.patrikstar.plaza.feature.tickets.contract.LayoutResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OfferResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OrderResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OrderStatuses
import io.github.patrikstar.plaza.feature.tickets.contract.PlanResponse
import io.github.patrikstar.plaza.feature.tickets.contract.SeatClasses
import io.github.patrikstar.plaza.feature.tickets.contract.SectionResponse
import io.github.patrikstar.plaza.feature.tickets.contract.ShapeKinds
import io.github.patrikstar.plaza.feature.tickets.contract.ShapeResponse
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsRules
import io.github.patrikstar.plaza.feature.tickets.contract.TrainResponse
import io.github.patrikstar.plaza.feature.tickets.database.CityEntity
import io.github.patrikstar.plaza.feature.tickets.database.OrderWithTickets
import io.github.patrikstar.plaza.feature.tickets.database.TicketEntity
import io.github.patrikstar.plaza.feature.tickets.database.TicketOrderEntity
import io.github.patrikstar.plaza.feature.tickets.database.TrainColumns
import io.github.patrikstar.plaza.feature.tickets.domain.City
import io.github.patrikstar.plaza.feature.tickets.domain.ClassOffer
import io.github.patrikstar.plaza.feature.tickets.domain.Offer
import io.github.patrikstar.plaza.feature.tickets.domain.OrderId
import io.github.patrikstar.plaza.feature.tickets.domain.OrderStatus
import io.github.patrikstar.plaza.feature.tickets.domain.PlanArea
import io.github.patrikstar.plaza.feature.tickets.domain.PlanSeat
import io.github.patrikstar.plaza.feature.tickets.domain.PlanSection
import io.github.patrikstar.plaza.feature.tickets.domain.PlanShape
import io.github.patrikstar.plaza.feature.tickets.domain.PlanShapeKind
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
    CityEntity(id, name, Json.encodeToString(namesSerializer, localNames), timeZone)

internal fun CityEntity.toDomain() =
    City(id, name, Json.decodeFromString(namesSerializer, localNames), TimeZoneContext.System.get(timeZone))

private val namesSerializer = MapSerializer(String.serializer(), String.serializer())

/** Cities by their ids. One that isn't loaded yet is called by its id. */
internal class KnownCities(cities: List<City>) {
    private val byId = cities.associateBy { it.id }

    fun get(id: String): City = byId[id] ?: City(id, name = id, localNames = emptyMap(), timeZone = TimeZone.UTC)
}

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
        PlanSeat(seatId(it), it.number, seatClassOf(it.seatClass), PlanArea(it.x, it.y, it.width, it.height))
    },
    shapes = layout.shapes.mapNotNull { it.toDomain() },
)

/** `null` for a kind of a newer server: the seats are what matters. */
private fun ShapeResponse.toDomain(): PlanShape? {
    val shape = when (kind) {
        ShapeKinds.TABLE -> PlanShapeKind.Table
        ShapeKinds.WALL -> PlanShapeKind.Wall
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
    totalMinor = totalMinor,
    currencyCode = currency,
)

private fun TrainResponse.toColumns() =
    TrainColumns(number = number, fromCity = from, toCity = to, arrivesAt = arrivesAt)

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
        )
    },
    total = money(order.totalMinor, order.currencyCode),
)

private fun TrainColumns.toDomain(cities: KnownCities) =
    TrainTrip(number, cities.get(fromCity), cities.get(toCity), Instant.fromEpochMilliseconds(arrivesAt))

private fun seatClassOf(key: String): SeatClass = when (key) {
    SeatClasses.FIRST -> SeatClass.First
    SeatClasses.SECOND -> SeatClass.Second
    SeatClasses.LOWER_BERTH -> SeatClass.LowerBerth
    SeatClasses.UPPER_BERTH -> SeatClass.UpperBerth
    else -> SeatClass.Other
}

private fun money(minor: Long, currencyCode: String): Money = Money(minor, bankCurrency(currencyCode))
