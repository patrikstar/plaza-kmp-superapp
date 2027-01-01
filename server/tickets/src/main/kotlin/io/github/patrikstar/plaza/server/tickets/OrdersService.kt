package io.github.patrikstar.plaza.server.tickets

import io.github.patrikstar.plaza.feature.tickets.contract.EventKinds
import io.github.patrikstar.plaza.feature.tickets.contract.HoldRequest
import io.github.patrikstar.plaza.feature.tickets.contract.OrderResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OrderStatuses
import io.github.patrikstar.plaza.feature.tickets.contract.OrdersResponse
import io.github.patrikstar.plaza.feature.tickets.contract.PayRequest
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsApiErrorCodes
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsRules
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsSignal
import io.github.patrikstar.plaza.server.common.ApiException
import io.github.patrikstar.plaza.server.common.EntryCard
import io.github.patrikstar.plaza.server.common.EntryKind
import io.github.patrikstar.plaza.server.common.Ledger
import io.github.patrikstar.plaza.server.common.LedgerEntry
import io.github.patrikstar.plaza.server.common.LedgerWriter
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.conflict
import io.github.patrikstar.plaza.server.common.invalid
import io.github.patrikstar.plaza.server.common.notFound
import io.github.patrikstar.plaza.server.common.uuid
import io.github.patrikstar.plaza.server.common.validationFailed
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.FieldError
import io.ktor.http.HttpStatusCode
import java.security.SecureRandom
import java.time.Clock
import java.util.Base64
import java.util.UUID
import kotlin.time.Duration.Companion.minutes

/**
 * Holding seats, paying for them and giving them back (ADR-056). Every write can be repeated: an app that never got the
 * answer sends it again. Locks are taken in one order: money, events, then the order.
 */
internal class OrdersService(
    private val store: TicketsStore,
    private val ledger: Ledger,
    private val news: SeatNews,
    private val live: LiveConnections,
    private val clock: Clock,
) {
    private val random = SecureRandom()

    suspend fun mine(userId: UUID): OrdersResponse = store.transaction {
        val now = clock.millis()
        val orders = ordersOf(userId).filterNot { it.isOver(now) }
        val tickets = tickets(orders.map { it.id })
        OrdersResponse(
            orders.map { it.toResponse(eventOf(it), tickets[it.id].orEmpty(), now) }
                .sortedByDescending { it.event.startsAt },
        )
    }

    suspend fun hold(userId: UUID, orderId: String, request: HoldRequest): OrderResponse {
        val id = uuid(orderId)
        val eventId = uuid(request.eventId)
        val seatIds = request.seatIds.toSet()
        val isCountFine = seatIds.size == request.seatIds.size && seatIds.size in 1..TicketsRules.MAX_SEATS
        if (!isCountFine) throw wrongSeats()
        var before: OrderRecord? = null
        val answer = store.transaction {
            before = heldBy(userId)
            lockEvents(setOfNotNull(eventId, before?.eventId))
            // After the lock: the same request may have been a moment faster.
            val known = order(id)
            if (known != null) return@transaction repeated(known, userId, eventId, seatIds)
            val event = event(eventId) ?: throw notFound("This event")
            if (event.startsAt <= clock.millis()) throw eventStarted()
            val plan = Plans.get(event.planId)
            if (!plan.seats.keys.containsAll(seatIds)) throw wrongSeats()
            before?.let { deleteHeld(it.id) }
            val heldUntil = minOf(clock.millis() + HOLD.inWholeMilliseconds, event.startsAt)
            val order = OrderRecord(id, userId, eventId, OrderStatuses.HELD, heldUntil)
            if (!addOrder(order)) throw idTaken()
            val gone = seatIds.filterNot { takeSeat(eventId, it, id) }
            if (gone.isNotEmpty()) throw seatsTaken(gone)
            val prices = prices(eventId)
            val tickets = seatIds.map { TicketRecord(it, prices.getValue(plan.seats.getValue(it).seatClass)) }
            addTickets(id, tickets)
            order.toResponse(event, tickets, clock.millis())
        }
        setOfNotNull(eventId, before?.eventId).forEach(news::seatsChanged)
        live.send(userId, TicketsSignal.CHANGED)
        return answer
    }

    /** Nothing to do for one that is gone already. */
    suspend fun giveUp(userId: UUID, orderId: String) {
        val id = uuid(orderId)
        val eventId = store.transaction {
            val order = lockOrder(id) ?: return@transaction null
            order.requireOwner(userId)
            when (order.status) {
                OrderStatuses.PAID -> throw conflict(TicketsApiErrorCodes.ALREADY_PAID, "It can only be refunded")
                OrderStatuses.REFUNDED -> throw alreadyRefunded()
            }
            deleteHeld(id)
            order.eventId
        } ?: return
        news.seatsChanged(eventId)
        live.send(userId, TicketsSignal.CHANGED)
    }

    suspend fun pay(userId: UUID, orderId: String, request: PayRequest) {
        val id = uuid(orderId)
        val cardId = uuid(request.cardId)
        changeWithMoney(userId) { writer ->
            // Nobody knows whose it was: its row is gone with its time.
            val order = lockOrder(id) ?: throw holdOver()
            order.requireOwner(userId)
            if (order.status == OrderStatuses.PAID) return@changeWithMoney
            if (order.status == OrderStatuses.REFUNDED) throw alreadyRefunded()
            if (order.isOver(clock.millis())) throw holdOver()
            val tickets = tickets(id)
            writer.charge(userId, cardId, eventOf(order), tickets.sumOf { it.priceMinor })
            updateStatus(id, OrderStatuses.PAID)
            tickets.forEach { setCode(id, it.seatId, newCode()) }
        }
    }

    suspend fun refund(userId: UUID, orderId: String) {
        val id = uuid(orderId)
        var freedIn: UUID? = null
        changeWithMoney(userId) { writer ->
            val order = lockOrder(id) ?: throw noSuchOrder()
            order.requireOwner(userId)
            if (order.status == OrderStatuses.REFUNDED) return@changeWithMoney
            if (order.status == OrderStatuses.HELD) throw noSuchOrder()
            val event = eventOf(order)
            if (event.startsAt <= clock.millis()) throw eventStarted()
            // Not the card's account: both may be closed by now, and there is one account in a currency.
            val account = ledger.openAccounts(userId).find { it.currency == event.currency }
                ?: throw conflict(TicketsApiErrorCodes.NO_ACCOUNT, "There is no account to give the money back to")
            val tickets = tickets(id)
            writer.add(account, LedgerEntry(tickets.sumOf { it.priceMinor }, EntryKind.Refund, event.title))
            updateStatus(id, OrderStatuses.REFUNDED)
            tickets.forEach { setCode(id, it.seatId, null) }
            freeSeatsOf(id)
            freedIn = event.id
        }
        freedIn?.let(news::seatsChanged)
    }

    /** Frees the seats nobody has paid for in time. */
    suspend fun endHoldsOver() {
        store.transaction { holdsOver(clock.millis(), AT_ONCE) }.forEach { id ->
            val ended = store.transaction {
                // Paid at the last moment, or ended by another server.
                lockOrder(id)?.takeIf { it.isOver(clock.millis()) }?.also { deleteHeld(id) }
            } ?: return@forEach
            news.seatsChanged(ended.eventId)
            live.send(ended.userId, TicketsSignal.CHANGED)
        }
    }

    private suspend fun changeWithMoney(userId: UUID, change: TicketsRecords.(LedgerWriter) -> Unit) {
        val changedOwners = store.transaction { ledger.change(setOf(userId)) { change(this) } }
        ledger.announce(changedOwners)
        live.send(userId, TicketsSignal.CHANGED)
    }

    private fun LedgerWriter.charge(userId: UUID, cardId: UUID, event: EventRecord, totalMinor: Long) {
        val card = ledger.findCard(cardId)
        if (card == null || card.account.userId != userId || card.account.currency != event.currency) {
            throw conflict(TicketsApiErrorCodes.CARD_UNUSABLE, "This card can't pay for it")
        }
        if (card.isFrozen) throw conflict(TicketsApiErrorCodes.CARD_FROZEN, "The card is frozen")
        if (balance(card.account) < totalMinor) {
            throw conflict(TicketsApiErrorCodes.NOT_ENOUGH_MONEY, "There isn't enough money on the account")
        }
        val line = LedgerEntry(
            amountMinor = -totalMinor,
            kind = EntryKind.CardPayment,
            title = event.title,
            card = EntryCard(card.id, budgetCategoryOf(event.kind)),
        )
        add(card.account, line)
    }

    /** The answer to a request that was sent before; other seats under the same id are a mistake of the app. */
    private fun TicketsRecords.repeated(
        order: OrderRecord,
        userId: UUID,
        eventId: UUID,
        seatIds: Set<String>,
    ): OrderResponse {
        val tickets = tickets(order.id)
        val isSame = order.userId == userId && order.eventId == eventId &&
            tickets.mapTo(mutableSetOf()) { it.seatId } == seatIds
        if (!isSame) throw idTaken()
        if (order.isOver(clock.millis())) throw holdOver()
        return order.toResponse(eventOf(order), tickets, clock.millis())
    }

    private fun TicketsRecords.eventOf(order: OrderRecord): EventRecord =
        checkNotNull(event(order.eventId)) { "The order ${order.id} has no event" }

    private fun newCode(): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(CODE_BYTES).also(random::nextBytes))

    private companion object {
        val HOLD = TicketsRules.HOLD_MINUTES.minutes
        const val AT_ONCE = 100
        const val CODE_BYTES = 16
    }
}

private fun OrderRecord.isOver(now: Long): Boolean = heldUntil != null && heldUntil <= now

private fun OrderRecord.requireOwner(userId: UUID) {
    if (this.userId != userId) throw noSuchOrder()
}

/** One of the Budget's preset keys. */
private fun budgetCategoryOf(eventKind: String): String = when (eventKind) {
    EventKinds.TRAIN -> "transport"
    else -> "entertainment"
}

private fun wrongSeats() = validationFailed(listOfNotNull(invalid("seatIds") { true }))

private fun seatsTaken(seatIds: List<String>) = ApiException(
    status = HttpStatusCode.Conflict,
    code = TicketsApiErrorCodes.SEATS_TAKEN,
    title = "Some of the seats are taken",
    fieldErrors = seatIds.map { FieldError(it, TicketsApiErrorCodes.SEATS_TAKEN) },
)

private fun eventStarted() = conflict(TicketsApiErrorCodes.EVENT_STARTED, "It has begun")

private fun holdOver() = conflict(TicketsApiErrorCodes.HOLD_OVER, "The time to pay is over")

private fun alreadyRefunded() = conflict(TicketsApiErrorCodes.ALREADY_REFUNDED, "The tickets were given back")

private fun idTaken() = conflict(ApiErrorCodes.VERSION_CONFLICT, "Another order has this id, or seats are being held")

private fun noSuchOrder() = notFound("This order")
