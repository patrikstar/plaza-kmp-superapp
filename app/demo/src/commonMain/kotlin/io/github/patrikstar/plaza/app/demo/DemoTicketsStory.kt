package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.tickets.contract.OrderResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OrderStatuses
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/** Tickets that were bought before the demo began; their payments are in the history of the account. */
internal class DemoBoughtOrder(val order: OrderResponse, val paidAt: Instant)

/** A trip that was, one that is still to come, and a film. */
internal fun demoTicketOrders(now: Instant): List<DemoBoughtOrder> = listOf(
    bought(now, "past", series = "101", inDays = -12, seatIds = listOf("2-17"), paidAgo = 15.days),
    bought(now, "coming", series = "202", inDays = 3, seatIds = listOf("4-13", "4-14"), paidAgo = 2.days),
    bought(now, "film", series = "film11940", inDays = 1, seatIds = listOf("1-7-8", "1-7-9"), paidAgo = 1.days),
)

private fun bought(
    now: Instant,
    key: String,
    series: String,
    inDays: Int,
    seatIds: List<String>,
    paidAgo: Duration,
): DemoBoughtOrder {
    val taken = (demoTrains + demoShowings).first { it.key == series }
    val day = now.toLocalDateTime(TicketsTimeZone).date.plus(inDays, DateTimeUnit.DAY)
    val tickets = seatIds.map { taken.ticket(taken.plan.seats.getValue(it)).copy(code = demoTicketCode()) }
    val order = OrderResponse(
        id = "demo-tickets-$key",
        event = taken.on(day),
        status = OrderStatuses.PAID,
        tickets = tickets,
        totalMinor = tickets.sumOf { it.priceMinor },
        currency = TICKETS_CURRENCY,
    )
    return DemoBoughtOrder(order, paidAt = now - paidAgo)
}

/** As long as the server's. */
internal fun demoTicketCode(): String = buildString { repeat(CODE_LENGTH) { append(CODE_LETTERS.random(Random)) } }

private const val CODE_LENGTH = 22
private val CODE_LETTERS = ('a'..'z') + ('A'..'Z') + ('0'..'9')
