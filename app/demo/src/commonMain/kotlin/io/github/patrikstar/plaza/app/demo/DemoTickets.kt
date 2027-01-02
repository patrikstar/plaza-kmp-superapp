package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.accounts.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.tickets.contract.CitiesResponse
import io.github.patrikstar.plaza.feature.tickets.contract.ClassOfferResponse
import io.github.patrikstar.plaza.feature.tickets.contract.EventKinds
import io.github.patrikstar.plaza.feature.tickets.contract.EventResponse
import io.github.patrikstar.plaza.feature.tickets.contract.FilmsResponse
import io.github.patrikstar.plaza.feature.tickets.contract.HoldRequest
import io.github.patrikstar.plaza.feature.tickets.contract.OfferResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OrderResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OrderStatuses
import io.github.patrikstar.plaza.feature.tickets.contract.OrdersResponse
import io.github.patrikstar.plaza.feature.tickets.contract.PayRequest
import io.github.patrikstar.plaza.feature.tickets.contract.PlanResponse
import io.github.patrikstar.plaza.feature.tickets.contract.ShowingsResponse
import io.github.patrikstar.plaza.feature.tickets.contract.TakenSeatsResponse
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsApiErrorCodes
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsRules
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsSignal
import io.github.patrikstar.plaza.feature.tickets.contract.TrainsResponse
import io.ktor.http.HttpMethod
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate

/**
 * Trains and films with seats, as in `server/tickets` (ADR-056). Other passengers have taken a part of all seats, and one of them
 * comes or goes every few seconds while the app looks at it.
 */
internal class DemoTickets(
    private val clock: Clock,
    private val accounts: DemoAccounts,
    private val happen: Happen,
) {
    private class DemoOrder(val order: OrderResponse, val payUntil: Instant? = null)

    private val orders = demoTicketOrders(clock.now())
        .associateTo(LinkedHashMap()) { it.order.id to DemoOrder(it.order) }

    /** Seats of the other passengers by the event's id. */
    private val passengers = HashMap<String, MutableSet<String>>()

    /** How many more times passengers move, by the event's id. */
    private val movesLeft = HashMap<String, Int>()

    fun answer(request: DemoRequest): DemoAnswer {
        val id = request.path.getOrNull(ID)
        return when (request.path.getOrNull(ID - 1)) {
            "cities" -> DemoAnswer.ok(CitiesResponse.serializer(), CitiesResponse(demoCities))
            "trains" -> DemoAnswer.ok(TrainsResponse.serializer(), TrainsResponse(trains(request)))
            "films" -> films(id, request)
            "plans" -> {
                val plan = id?.let(DemoSeatPlan::find) ?: return DemoAnswer.notFound
                DemoAnswer.ok(PlanResponse.serializer(), plan.drawing)
            }
            "events" -> {
                val (series, event) = id?.let(DemoEventSeries::find) ?: return DemoAnswer.notFound
                watch(series, event)
                DemoAnswer.ok(TakenSeatsResponse.serializer(), TakenSeatsResponse(taken(series, event.id).toList()))
            }
            "orders" -> if (id == null) mine() else changeOrder(id, request)
            else -> DemoAnswer.notFound
        }
    }

    private fun mine() =
        DemoAnswer.ok(OrdersResponse.serializer(), OrdersResponse(orders.values.map { it.toResponse() }))

    private fun changeOrder(id: String, request: DemoRequest): DemoAnswer = when (request.path.getOrNull(ID + 1)) {
        null -> if (request.method == HttpMethod.Delete) {
            giveUp(id)
        } else {
            hold(id, request.read(HoldRequest.serializer()))
        }
        "paid" -> pay(id, request.read(PayRequest.serializer()).cardId)
        "refunded" -> refund(id)
        else -> DemoAnswer.notFound
    }

    private fun trains(request: DemoRequest): List<OfferResponse> {
        val day = LocalDate.parse(request.query["on"].orEmpty())
        return offers(
            demoTrains.filter { it.from.id == request.query["from"] && it.to.id == request.query["to"] },
            day,
        )
    }

    private fun films(id: String?, request: DemoRequest): DemoAnswer {
        if (id == null) return DemoAnswer.ok(FilmsResponse.serializer(), FilmsResponse(demoFilms, KYIV_TIME))
        val showings = demoShowings.filter { it.film.id == id }.ifEmpty { return DemoAnswer.notFound }
        val day = LocalDate.parse(request.query["on"].orEmpty())
        return DemoAnswer.ok(ShowingsResponse.serializer(), ShowingsResponse(offers(showings, day)))
    }

    /** Those of a [day] that are still to begin. */
    private fun offers(all: List<DemoEventSeries>, day: LocalDate): List<OfferResponse> =
        all.map { it to it.on(day) }
            .filter { (_, event) -> !event.hasStarted(clock.now()) }
            .sortedBy { (_, event) -> event.startsAt }
            .map { (series, event) -> OfferResponse(event, classes(series, event.id)) }

    private fun classes(series: DemoEventSeries, eventId: String): List<ClassOfferResponse> {
        val taken = taken(series, eventId)
        return series.plan.seats.values.groupBy { it.seatClass }.map { (seatClass, seats) ->
            ClassOfferResponse(
                seatClass = seatClass,
                priceMinor = series.priceMinor(seatClass),
                currency = TICKETS_CURRENCY,
                free = seats.count { it.id !in taken },
            )
        }.sortedBy { it.priceMinor }
    }

    private fun taken(series: DemoEventSeries, eventId: String): Set<String> =
        passengers(series, eventId) + mySeats(eventId)

    private fun mySeats(eventId: String): Set<String> = orders.values
        .filter { it.order.event.id == eventId && it.order.status != OrderStatuses.REFUNDED }
        .flatMapTo(HashSet()) { order -> order.order.tickets.map { it.seatId } }

    /** The same event is as full whenever the demo is started. */
    private fun passengers(
        series: DemoEventSeries,
        eventId: String,
    ): MutableSet<String> = passengers.getOrPut(eventId) {
        val random = Random(eventId.hashCode())
        val seats = series.plan.seats.keys
        val share = random.nextDouble(EMPTIEST, FULLEST)
        (seats.shuffled(random).take((seats.size * share).toInt()) - mySeats(eventId)).toMutableSet()
    }

    /** Asking again begins the time anew. */
    private fun watch(series: DemoEventSeries, event: EventResponse) {
        val isWatched = event.id in movesLeft
        movesLeft[event.id] = (TicketsRules.WATCHING_MINUTES.minutes / PASSENGER_EVERY).toInt()
        if (isWatched) return
        happen {
            while (event.id in movesLeft) {
                delay(PASSENGER_EVERY)
                step {
                    movePassenger(series, event.id)
                    val left = movesLeft.getValue(event.id) - 1
                    if (left > 0) movesLeft[event.id] = left else movesLeft.remove(event.id)
                    TicketsSignal.seatsChanged(event.id)
                }
            }
        }
    }

    private fun movePassenger(series: DemoEventSeries, eventId: String) {
        val seats = passengers(series, eventId)
        val free = series.plan.seats.keys - taken(series, eventId)
        val hasRoom = seats.size < series.plan.seats.size * ALMOST_FULL && free.isNotEmpty()
        if (hasRoom && Random.nextDouble() < COMES) seats += free.random() else seats -= seats.random()
    }

    private fun hold(id: String, request: HoldRequest): DemoAnswer {
        val (series, event) = DemoEventSeries.find(request.eventId) ?: return DemoAnswer.notFound
        val seats = request.seatIds.map { series.plan.seats[it] ?: return DemoAnswer.notFound }
        val known = orders[id]
        when (known?.order?.status) {
            OrderStatuses.HELD -> return DemoAnswer.ok(OrderResponse.serializer(), known.toResponse())
            OrderStatuses.PAID -> return conflict(TicketsApiErrorCodes.ALREADY_PAID)
            OrderStatuses.REFUNDED -> return conflict(TicketsApiErrorCodes.ALREADY_REFUNDED)
        }
        if (event.hasStarted(clock.now())) return conflict(TicketsApiErrorCodes.EVENT_STARTED)
        val heldBefore = orders.values.firstOrNull { it.order.status == OrderStatuses.HELD }?.order
        val free = heldBefore?.tickets.orEmpty().map {
            it.seatId
        }.takeIf { heldBefore?.event?.id == event.id }.orEmpty()
        val taken = taken(series, event.id) - free.toSet()
        if (seats.any { it.id in taken }) return conflict(TicketsApiErrorCodes.SEATS_TAKEN)

        heldBefore?.let { orders.remove(it.id) }
        val tickets = seats.map(series::ticket)
        val order = DemoOrder(
            order = OrderResponse(
                id = id,
                event = event,
                status = OrderStatuses.HELD,
                tickets = tickets,
                totalMinor = tickets.sumOf { it.priceMinor },
                currency = TICKETS_CURRENCY,
            ),
            payUntil = clock.now() + HOLD,
        )
        orders[id] = order
        endHold(id)
        tellTheApp()
        return DemoAnswer.ok(OrderResponse.serializer(), order.toResponse())
    }

    private fun endHold(id: String) = happen {
        delay(HOLD)
        step {
            if (orders[id]?.order?.status == OrderStatuses.HELD) orders.remove(id)
            TicketsSignal.CHANGED
        }
    }

    private fun giveUp(id: String): DemoAnswer {
        val order = orders[id]?.order ?: return DemoAnswer.done
        if (order.status != OrderStatuses.HELD) return conflict(TicketsApiErrorCodes.ALREADY_PAID)
        orders.remove(id)
        return tellTheApp()
    }

    private fun pay(id: String, cardId: String): DemoAnswer {
        val order = orders[id]?.order ?: return conflict(TicketsApiErrorCodes.HOLD_OVER)
        if (order.status == OrderStatuses.PAID) return DemoAnswer.done
        if (order.status == OrderStatuses.REFUNDED) return conflict(TicketsApiErrorCodes.ALREADY_REFUNDED)
        val card = accounts.findCard(cardId) ?: return conflict(TicketsApiErrorCodes.CARD_UNUSABLE)
        val account = accounts.findOpen(card.accountId)?.takeIf { it.currency == order.currency }
            ?: return conflict(TicketsApiErrorCodes.CARD_UNUSABLE)
        if (card.isFrozen) return conflict(TicketsApiErrorCodes.CARD_FROZEN)
        if (account.balanceMinor < order.totalMinor) return conflict(TicketsApiErrorCodes.NOT_ENOUGH_MONEY)
        accounts.add(
            accountId = account.id,
            amountMinor = -order.totalMinor,
            kind = TransactionKinds.CARD_PAYMENT,
            title = order.event.title,
            card = card,
            categoryKey = order.event.categoryKey,
        )
        val tickets = order.tickets.map { it.copy(code = demoTicketCode()) }
        orders[id] = DemoOrder(order.copy(status = OrderStatuses.PAID, tickets = tickets))
        return tellTheApp()
    }

    private fun refund(id: String): DemoAnswer {
        val order = orders[id]?.order ?: return DemoAnswer.notFound
        if (order.status == OrderStatuses.REFUNDED) return DemoAnswer.done
        if (order.status != OrderStatuses.PAID) return DemoAnswer.notFound
        if (order.event.hasStarted(clock.now())) return conflict(TicketsApiErrorCodes.EVENT_STARTED)
        val account = accounts.findOpenIn(order.currency) ?: return conflict(TicketsApiErrorCodes.NO_ACCOUNT)
        accounts.add(account.id, order.totalMinor, TransactionKinds.REFUND, order.event.title)
        val tickets = order.tickets.map { it.copy(code = null) }
        orders[id] = DemoOrder(order.copy(status = OrderStatuses.REFUNDED, tickets = tickets))
        return tellTheApp()
    }

    private fun DemoOrder.toResponse(): OrderResponse =
        order.copy(secondsLeft = payUntil?.let { (it - clock.now()).inWholeSeconds.coerceAtLeast(0) })

    private fun tellTheApp(): DemoAnswer {
        happen { step { TicketsSignal.CHANGED } }
        return DemoAnswer.done
    }

    private companion object {
        /** Of `/v1/tickets/{resource}/{id}`. */
        const val ID = 3
        const val EMPTIEST = 0.2
        const val FULLEST = 0.7
        const val ALMOST_FULL = 0.85

        /** How often a passenger comes and not goes. */
        const val COMES = 0.75
        val PASSENGER_EVERY = 4.seconds
        val HOLD = TicketsRules.HOLD_MINUTES.minutes
    }
}

/** One of the Budget's preset keys. */
internal val EventResponse.categoryKey: String get() = if (kind == EventKinds.TRAIN) "transport" else "entertainment"
