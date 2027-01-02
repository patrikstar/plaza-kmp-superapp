package io.github.patrikstar.plaza.server.tickets

import io.github.patrikstar.plaza.feature.tickets.contract.OrderStatuses
import io.github.patrikstar.plaza.server.common.inTransaction
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.bankCurrency
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.notExists
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

internal class CityRecord(val id: String, val name: String, val ukrainianName: String, val timeZone: ZoneId)

/**
 * A line of the timetable.
 *
 * @property departsAt by the clock in the city [from].
 * @property priceMinor of the ordinary class.
 */
internal class TrainRecord(
    val number: String,
    val from: String,
    val to: String,
    val departsAt: LocalTime,
    val minutes: Int,
    val planId: String,
    val priceMinor: Long,
)

/** @property genre a key of the contract, like [motif]. @property topColor `#RRGGBB`, like [bottomColor]. */
internal class FilmRecord(
    val id: String,
    val title: String,
    val ukrainianTitle: String,
    val description: String,
    val ukrainianDescription: String,
    val genre: String,
    val minutes: Int,
    val minAge: Int,
    val motif: String,
    val topColor: String,
    val bottomColor: String,
)

/**
 * A film in a hall, at the same time every day.
 *
 * @property startsAt by the clock where the cinema is.
 * @property priceMinor of an ordinary seat.
 */
internal class ShowingRecord(
    val id: String,
    val film: FilmRecord,
    val hall: String,
    val startsAt: LocalTime,
    val priceMinor: Long,
)

/** @property train set when it is one, like [showing]. */
internal class EventRecord(
    val id: UUID,
    val kind: String,
    val title: String,
    val startsAt: Long,
    val timeZone: ZoneId,
    val planId: String,
    val currency: Currency,
    val train: TrainRecord? = null,
    val showing: ShowingRecord? = null,
)

/** @property heldUntil set while it is [OrderStatuses.HELD]. */
internal data class OrderRecord(
    val id: UUID,
    val userId: UUID,
    val eventId: UUID,
    val status: String,
    val heldUntil: Long?,
)

/** @property code set once it is paid. */
internal data class TicketRecord(val seatId: String, val priceMinor: Long, val code: String? = null)

internal class TicketsStore(private val database: Database) {
    /** See [inTransaction]. */
    suspend fun <R> transaction(block: TicketsRecords.() -> R): R =
        database.inTransaction { TicketsRecords.block() }
}

/** Works inside a [TicketsStore.transaction] only. The tables are created by `db/migration`, not from these objects. */
internal object TicketsRecords {

    fun cities(): List<CityRecord> = Cities.selectAll().orderBy(Cities.name).map {
        CityRecord(it[Cities.id], it[Cities.name], it[Cities.ukrainianName], ZoneId.of(it[Cities.timeZone]))
    }

    fun timetable(from: String, to: String): List<TrainRecord> = Trains.selectAll()
        .where { (Trains.from eq from) and (Trains.to eq to) }
        .orderBy(Trains.id)
        .map { it.toTrain() }

    fun films(): List<FilmRecord> = Films.selectAll().orderBy(Films.position).map { it.toFilm() }

    fun showings(filmId: String): List<ShowingRecord> = (Showings innerJoin Films).selectAll()
        .where { Showings.filmId eq filmId }
        .orderBy(Showings.startsAt)
        .map { it.toShowing() }

    /** `false` if this train on this day is there already, or this showing. */
    fun addEvent(event: EventRecord): Boolean = Events.insertIgnore {
        it[id] = event.id
        it[kind] = event.kind
        it[title] = event.title
        it[startsAt] = event.startsAt
        it[timeZone] = event.timeZone.id
        it[planId] = event.planId
        it[currencyCode] = event.currency.code
        it[trainId] = event.train?.number
        it[showingId] = event.showing?.id
    }.insertedCount > 0

    fun addPrices(eventId: UUID, prices: Map<String, Long>) {
        Prices.batchInsert(prices.entries) { (seatClass, amount) ->
            this[Prices.eventId] = eventId
            this[Prices.seatClass] = seatClass
            this[Prices.amountMinor] = amount
        }
    }

    fun trainEvents(numbers: List<String>, startsAt: Collection<Long>): List<EventRecord> = eventsWithDetails()
        .where { (Events.trainId inList numbers) and (Events.startsAt inList startsAt) }
        .orderBy(Events.startsAt)
        .map { it.toEvent() }

    fun showingEvents(ids: List<String>, startsAt: Collection<Long>): List<EventRecord> = eventsWithDetails()
        .where { (Events.showingId inList ids) and (Events.startsAt inList startsAt) }
        .orderBy(Events.startsAt)
        .map { it.toEvent() }

    fun event(id: UUID): EventRecord? = eventsWithDetails().where { Events.id eq id }.singleOrNull()?.toEvent()

    /**
     * Until the transaction ends nobody else takes seats there. Name all the events in one call: they are locked in one
     * order, or two people who change trains at once would wait for one another forever.
     */
    fun lockEvents(ids: Set<UUID>) {
        Events.select(Events.id).where { Events.id inList ids }.orderBy(Events.id).forUpdate().toList()
    }

    /** By class. */
    fun prices(eventId: UUID): Map<String, Long> = prices(listOf(eventId))[eventId].orEmpty()

    /** By event, then by class. */
    fun prices(eventIds: List<UUID>): Map<UUID, Map<String, Long>> = Prices.selectAll()
        .where { Prices.eventId inList eventIds }
        .groupBy { it[Prices.eventId] }
        .mapValues { (_, rows) -> rows.associate { it[Prices.seatClass] to it[Prices.amountMinor] } }

    fun takenSeats(eventId: UUID): List<String> = takenSeats(listOf(eventId))[eventId].orEmpty()

    /** By event. */
    fun takenSeats(eventIds: List<UUID>): Map<UUID, List<String>> = TakenSeats.selectAll()
        .where { TakenSeats.eventId inList eventIds }
        .groupBy({ it[TakenSeats.eventId] }, { it[TakenSeats.seatId] })

    /** Those of simulated passengers. */
    fun simulatedSeats(eventId: UUID): List<String> = TakenSeats.select(TakenSeats.seatId)
        .where { (TakenSeats.eventId eq eventId) and TakenSeats.orderId.isNull() }
        .map { it[TakenSeats.seatId] }

    /** `false` if somebody has it. */
    fun takeSeat(eventId: UUID, seatId: String, orderId: UUID?): Boolean = TakenSeats.insertIgnore {
        it[TakenSeats.eventId] = eventId
        it[TakenSeats.seatId] = seatId
        it[TakenSeats.orderId] = orderId
    }.insertedCount > 0

    /** For an event nobody else knows yet. */
    fun seatSimulated(eventId: UUID, seatIds: List<String>) {
        TakenSeats.batchInsert(seatIds) { seatId ->
            this[TakenSeats.eventId] = eventId
            this[TakenSeats.seatId] = seatId
        }
    }

    fun freeSimulatedSeat(eventId: UUID, seatId: String) {
        TakenSeats.deleteWhere {
            (TakenSeats.eventId eq eventId) and (TakenSeats.seatId eq seatId) and orderId.isNull()
        }
    }

    fun freeSeatsOf(orderId: UUID) {
        TakenSeats.deleteWhere { TakenSeats.orderId eq orderId }
    }

    /** `false` if there is one with this id, or its owner holds seats already. */
    fun addOrder(order: OrderRecord): Boolean = Orders.insertIgnore {
        it[id] = order.id
        it[userId] = order.userId
        it[eventId] = order.eventId
        it[status] = order.status
        it[heldUntil] = order.heldUntil
    }.insertedCount > 0

    fun updateStatus(orderId: UUID, status: String) {
        Orders.update({ Orders.id eq orderId }) {
            it[Orders.status] = status
            it[heldUntil] = null
        }
    }

    fun order(id: UUID): OrderRecord? = Orders.selectAll().where { Orders.id eq id }.singleOrNull()?.toOrder()

    /** Nobody else can change it until the transaction ends. */
    fun lockOrder(id: UUID): OrderRecord? =
        Orders.selectAll().where { Orders.id eq id }.forUpdate().singleOrNull()?.toOrder()

    fun ordersOf(userId: UUID): List<OrderRecord> =
        Orders.selectAll().where { Orders.userId eq userId }.map { it.toOrder() }

    fun heldBy(userId: UUID): OrderRecord? = Orders.selectAll()
        .where { (Orders.userId eq userId) and (Orders.status eq OrderStatuses.HELD) }
        .singleOrNull()?.toOrder()

    /** With its seats. Does nothing to one that was paid meanwhile. */
    fun deleteHeld(orderId: UUID) {
        Orders.deleteWhere { (Orders.id eq orderId) and (status eq OrderStatuses.HELD) }
    }

    fun holdsOver(now: Long, limit: Int): List<UUID> = Orders.select(Orders.id)
        .where { Orders.heldUntil lessEq now }
        .orderBy(Orders.heldUntil)
        .limit(limit)
        .map { it[Orders.id] }

    fun addTickets(orderId: UUID, tickets: List<TicketRecord>) {
        Tickets.batchInsert(tickets) { ticket ->
            this[Tickets.orderId] = orderId
            this[Tickets.seatId] = ticket.seatId
            this[Tickets.amountMinor] = ticket.priceMinor
        }
    }

    fun setCode(orderId: UUID, seatId: String, code: String?) {
        Tickets.update({ (Tickets.orderId eq orderId) and (Tickets.seatId eq seatId) }) { it[Tickets.code] = code }
    }

    fun tickets(orderId: UUID): List<TicketRecord> = tickets(listOf(orderId))[orderId].orEmpty()

    /** By order. */
    fun tickets(orderIds: List<UUID>): Map<UUID, List<TicketRecord>> = Tickets.selectAll()
        .where { Tickets.orderId inList orderIds }
        .groupBy(
            { it[Tickets.orderId] },
            { TicketRecord(it[Tickets.seatId], it[Tickets.amountMinor], it[Tickets.code]) },
        )

    /** Those that began before [moment] and that nobody has a ticket for. */
    fun deleteUnusedEvents(moment: Long) {
        Events.deleteWhere {
            (startsAt less moment) and notExists(Orders.selectAll().where { Orders.eventId eq Events.id })
        }
    }

    private fun eventsWithDetails() = (Events leftJoin Trains leftJoin Showings leftJoin Films).selectAll()

    private fun ResultRow.toEvent() = EventRecord(
        id = this[Events.id],
        kind = this[Events.kind],
        title = this[Events.title],
        startsAt = this[Events.startsAt],
        timeZone = ZoneId.of(this[Events.timeZone]),
        planId = this[Events.planId],
        currency = bankCurrency(this[Events.currencyCode]),
        train = this[Events.trainId]?.let { toTrain() },
        showing = this[Events.showingId]?.let { toShowing() },
    )

    private fun ResultRow.toShowing() = ShowingRecord(
        id = this[Showings.id],
        film = toFilm(),
        hall = this[Showings.hall],
        startsAt = LocalTime.parse(this[Showings.startsAt]),
        priceMinor = this[Showings.priceMinor],
    )

    private fun ResultRow.toFilm() = FilmRecord(
        id = this[Films.id],
        title = this[Films.title],
        ukrainianTitle = this[Films.ukrainianTitle],
        description = this[Films.description],
        ukrainianDescription = this[Films.ukrainianDescription],
        genre = this[Films.genre],
        minutes = this[Films.minutes],
        minAge = this[Films.minAge],
        motif = this[Films.motif],
        topColor = this[Films.topColor],
        bottomColor = this[Films.bottomColor],
    )

    private fun ResultRow.toTrain() = TrainRecord(
        number = this[Trains.id],
        from = this[Trains.from],
        to = this[Trains.to],
        departsAt = LocalTime.parse(this[Trains.departsAt]),
        minutes = this[Trains.minutes],
        planId = this[Trains.planId],
        priceMinor = this[Trains.priceMinor],
    )

    private fun ResultRow.toOrder() = OrderRecord(
        id = this[Orders.id],
        userId = this[Orders.userId],
        eventId = this[Orders.eventId],
        status = this[Orders.status],
        heldUntil = this[Orders.heldUntil],
    )
}

private object Cities : Table("tickets_city") {
    val id = text("id")
    val name = text("name")
    val ukrainianName = text("name_uk")
    val timeZone = text("time_zone")
}

private object Trains : Table("tickets_train") {
    val id = text("id")
    val from = text("from_city")
    val to = text("to_city")
    val departsAt = text("departs_at")
    val minutes = integer("minutes")
    val planId = text("plan_id")
    val priceMinor = long("price_minor")
}

private object Films : Table("tickets_film") {
    val id = text("id")
    val position = integer("position")
    val title = text("title")
    val ukrainianTitle = text("title_uk")
    val description = text("description")
    val ukrainianDescription = text("description_uk")
    val genre = text("genre")
    val minutes = integer("minutes")
    val minAge = integer("min_age")
    val motif = text("motif")
    val topColor = text("top_color")
    val bottomColor = text("bottom_color")
}

private object Showings : Table("tickets_showing") {
    val id = text("id")
    val filmId = text("film_id").references(Films.id)
    val hall = text("hall")
    val startsAt = text("starts_at")
    val priceMinor = long("price_minor")
}

private object Events : Table("tickets_event") {
    val id = javaUUID("id")
    val kind = text("kind")
    val title = text("title")
    val startsAt = long("starts_at")
    val timeZone = text("time_zone")
    val planId = text("plan_id")
    val currencyCode = text("currency_code")
    val trainId = text("train_id").references(Trains.id).nullable()
    val showingId = text("showing_id").references(Showings.id).nullable()
}

private object Prices : Table("tickets_price") {
    val eventId = javaUUID("event_id")
    val seatClass = text("seat_class")
    val amountMinor = long("amount_minor")
}

private object Orders : Table("tickets_order") {
    val id = javaUUID("id")
    val userId = javaUUID("user_id")
    val eventId = javaUUID("event_id")
    val status = text("status")
    val heldUntil = long("held_until").nullable()
}

private object Tickets : Table("tickets_ticket") {
    val orderId = javaUUID("order_id")
    val seatId = text("seat_id")
    val amountMinor = long("amount_minor")
    val code = text("code").nullable()
}

private object TakenSeats : Table("tickets_taken_seat") {
    val eventId = javaUUID("event_id")
    val seatId = text("seat_id")
    val orderId = javaUUID("order_id").nullable()
}
