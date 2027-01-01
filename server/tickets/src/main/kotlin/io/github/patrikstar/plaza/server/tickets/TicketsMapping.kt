package io.github.patrikstar.plaza.server.tickets

import io.github.patrikstar.plaza.feature.tickets.contract.EventResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OrderResponse
import io.github.patrikstar.plaza.feature.tickets.contract.TicketResponse
import io.github.patrikstar.plaza.feature.tickets.contract.TrainResponse
import kotlin.time.Duration.Companion.minutes

internal fun EventRecord.toResponse() = EventResponse(
    id = id.toString(),
    kind = kind,
    title = title,
    startsAt = startsAt,
    timeZone = timeZone.id,
    planId = planId,
    train = train?.let {
        TrainResponse(it.number, it.from, it.to, arrivesAt = startsAt + it.minutes.minutes.inWholeMilliseconds)
    },
)

internal fun OrderRecord.toResponse(event: EventRecord, tickets: List<TicketRecord>, now: Long): OrderResponse {
    val plan = Plans.get(event.planId)
    return OrderResponse(
        id = id.toString(),
        event = event.toResponse(),
        status = status,
        // As on the plan, where seat 9 comes before seat 10.
        tickets = plan.seats.values.mapNotNull { seat ->
            tickets.find { it.seatId == seat.id }?.let {
                TicketResponse(seat.id, seat.section, seat.number, seat.seatClass, it.priceMinor, it.code)
            }
        },
        totalMinor = tickets.sumOf { it.priceMinor },
        currency = event.currency.code,
        secondsLeft = heldUntil?.let { (it - now).coerceAtLeast(0) / MILLIS_IN_SECOND },
    )
}

private const val MILLIS_IN_SECOND = 1_000
