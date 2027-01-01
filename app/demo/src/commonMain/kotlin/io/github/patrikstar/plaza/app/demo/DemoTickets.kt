package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.accounts.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.tickets.contract.CitiesResponse
import io.github.patrikstar.plaza.feature.tickets.contract.ClassOfferResponse
import io.github.patrikstar.plaza.feature.tickets.contract.EventResponse
import io.github.patrikstar.plaza.feature.tickets.contract.HoldRequest
import io.github.patrikstar.plaza.feature.tickets.contract.OfferResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OrderResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OrderStatuses
import io.github.patrikstar.plaza.feature.tickets.contract.OrdersResponse
import io.github.patrikstar.plaza.feature.tickets.contract.PayRequest
import io.github.patrikstar.plaza.feature.tickets.contract.PlanResponse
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
 * Trains with seats, as in `server/tickets` (ADR-056). Other passengers have taken a part of every train, and one of them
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
            "plans" -> {
                val plan = id?.let(DemoSeatPlan::find) ?: return DemoAnswer.notFound
                DemoAnswer.ok(PlanResponse.serializer(), plan.drawing)
            }
            "events" -> {
                val (train, event) = id?.let(::findEvent) ?: return DemoAnswer.notFound
                watch(train, event)
                DemoAnswer.ok(TakenSeatsResponse.serializer(), TakenSeatsResponse(taken(train, event.id).toList()))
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
        return demoTrains
            .filter { it.from.id == request.query["from"] && it.to.id == request.query["to"] }
            .map { it to it.on(day) }
            .filter { (_, event) -> !event.hasStarted(clock.now()) }
            .sortedBy { (_, event) -> event.startsAt }
            .map { (train, event) -> OfferResponse(event, classes(train, event.id)) }
    }

    private fun classes(train: DemoTrain, eventId: String): List<ClassOfferResponse> {
        val taken = taken(train, eventId)
        return train.plan.seats.values.groupBy { it.seatClass }.map { (seatClass, seats) ->
            ClassOfferResponse(
                seatClass = seatClass,
                priceMinor = train.priceMinor(seatClass),
                currency = TICKETS_CURRENCY,
                free = seats.count { it.id !in taken },
            )
        }.sortedBy { it.priceMinor }
    }

    private fun findEvent(id: String): Pair<DemoTrain, EventResponse>? {
        val train = demoTrains.firstOrNull { it.number == id.substringBefore('-') } ?: return null
        return train to train.on(LocalDate.parse(id.substringAfter('-')))
    }

    private fun taken(train: DemoTrain, eventId: String): Set<String> = passengers(train, eventId) + mySeats(eventId)

    private fun mySeats(eventId: String): Set<String> = orders.values
        .filter { it.order.event.id == eventId && it.order.status != OrderStatuses.REFUNDED }
        .flatMapTo(HashSet()) { order -> order.order.tickets.map { it.seatId } }

    /** The same train is as full whenever the demo is started. */
    private fun passengers(train: DemoTrain, eventId: String): MutableSet<String> = passengers.getOrPut(eventId) {
        val random = Random(eventId.hashCode())
        val seats = train.plan.seats.keys
        val share = random.nextDouble(EMPTIEST, FULLEST)
        (seats.shuffled(random).take((seats.size * share).toInt()) - mySeats(eventId)).toMutableSet()
    }

    /** Asking again begins the time anew. */
    private fun watch(train: DemoTrain, event: EventResponse) {
        val isWatched = event.id in movesLeft
        movesLeft[event.id] = (TicketsRules.WATCHING_MINUTES.minutes / PASSENGER_EVERY).toInt()
        if (isWatched) return
        happen {
            while (event.id in movesLeft) {
                delay(PASSENGER_EVERY)
                step {
                    movePassenger(train, event.id)
                    val left = movesLeft.getValue(event.id) - 1
                    if (left > 0) movesLeft[event.id] = left else movesLeft.remove(event.id)
                    TicketsSignal.seatsChanged(event.id)
                }
            }
        }
    }

    private fun movePassenger(train: DemoTrain, eventId: String) {
        val seats = passengers(train, eventId)
        val free = train.plan.seats.keys - taken(train, eventId)
        val hasRoom = seats.size < train.plan.seats.size * ALMOST_FULL && free.isNotEmpty()
        if (hasRoom && Random.nextDouble() < COMES) seats += free.random() else seats -= seats.random()
    }

    private fun hold(id: String, request: HoldRequest): DemoAnswer {
        val (train, event) = findEvent(request.eventId) ?: return DemoAnswer.notFound
        val seats = request.seatIds.map { train.plan.seats[it] ?: return DemoAnswer.notFound }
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
        val taken = taken(train, event.id) - free.toSet()
        if (seats.any { it.id in taken }) return conflict(TicketsApiErrorCodes.SEATS_TAKEN)

        heldBefore?.let { orders.remove(it.id) }
        val tickets = seats.map(train::ticket)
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
            categoryKey = TICKETS_CATEGORY,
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

internal const val TICKETS_CATEGORY = "transport"
