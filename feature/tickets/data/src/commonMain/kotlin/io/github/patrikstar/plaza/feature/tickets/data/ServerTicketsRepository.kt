package io.github.patrikstar.plaza.feature.tickets.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.common.time.Now
import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.followServer
import io.github.patrikstar.plaza.core.network.retryingForever
import io.github.patrikstar.plaza.feature.tickets.contract.HoldRequest
import io.github.patrikstar.plaza.feature.tickets.contract.OrderResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OrderStatuses
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsRules
import io.github.patrikstar.plaza.feature.tickets.database.OrderWithTickets
import io.github.patrikstar.plaza.feature.tickets.database.TicketsDao
import io.github.patrikstar.plaza.feature.tickets.domain.City
import io.github.patrikstar.plaza.feature.tickets.domain.Film
import io.github.patrikstar.plaza.feature.tickets.domain.Offer
import io.github.patrikstar.plaza.feature.tickets.domain.OrderId
import io.github.patrikstar.plaza.feature.tickets.domain.SeatPlan
import io.github.patrikstar.plaza.feature.tickets.domain.TicketOrder
import io.github.patrikstar.plaza.feature.tickets.domain.TicketsErrorCodes
import io.github.patrikstar.plaza.feature.tickets.domain.TicketsRepository
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate

/**
 * Room has everything I bought, and [run] keeps it so (ADR-056). Everything else is about to change or can't be used without a
 * connection, so it is only in memory. A change goes to the server first.
 */
internal class ServerTicketsRepository(
    private val server: TicketsServer,
    private val dao: TicketsDao,
    private val transactions: DatabaseTransactions,
    private val currentUser: CurrentUser,
    private val now: Now,
) : TicketsRepository {

    /** One request about my orders at a time, or an older answer could replace a newer one. */
    private val ordering = Mutex()

    private val held = MutableStateFlow<HeldOrder?>(null)
    private val offers = MutableStateFlow<Map<String, Offer>>(emptyMap())
    private val films = MutableStateFlow<Map<String, Film>>(emptyMap())
    private val plans = MutableStateFlow<Map<String, SeatPlan>>(emptyMap())

    /** Ids of events whose taken seats have to be asked for again. */
    private val outdatedSeats = MutableSharedFlow<String>(extraBufferCapacity = 1)

    /** Follows the signed-in user's orders. Never returns. */
    suspend fun run(): Nothing = try {
        followServer(server::listen, beforeListening = ::refreshCities, refresh = ::refresh)
    } finally {
        // Nothing of the user's session stays (ADR-034).
        held.value = null
        offers.value = emptyMap()
    }

    override fun observeCities(): Flow<List<City>> = flow {
        if (dao.observeCities().first().isEmpty()) refreshCities().getOrThrow()
        emitAll(observeKnownCities())
    }

    private fun observeKnownCities(): Flow<List<City>> =
        dao.observeCities().distinctUntilChanged().map { cities -> cities.map { it.toDomain() } }

    private suspend fun knownCities() = KnownCities(observeKnownCities().first())

    override suspend fun trains(fromCityId: String, toCityId: String, day: LocalDate): Outcome<List<Offer>> =
        outcomeOf {
            val found = server.trains(fromCityId, toCityId, day.toString()).getOrThrow().trains
            val cities = knownCities()
            found.map { it.toDomain(cities) }.also(::remember)
        }

    override suspend fun films(): Outcome<List<Film>> = outcomeOf {
        server.films().getOrThrow().toDomain().also { found -> films.value = found.associateBy { it.id } }
    }

    override fun findFilm(filmId: String): Film? = films.value[filmId]

    override suspend fun showings(filmId: String, day: LocalDate): Outcome<List<Offer>> = outcomeOf {
        val found = server.showings(filmId, day.toString()).getOrThrow().showings
        val cities = knownCities()
        found.map { it.toDomain(cities) }.also(::remember)
    }

    private fun remember(found: List<Offer>) = offers.update { known -> known + found.associateBy { it.event.id } }

    override fun findOffer(eventId: String): Offer? = offers.value[eventId]

    /** A plan never changes under its id. */
    override suspend fun plan(planId: String): Outcome<SeatPlan> = outcomeOf {
        plans.value[planId] ?: server.plan(planId).getOrThrow().toDomain().also { plan ->
            plans.update { it + (planId to plan) }
        }
    }

    override fun observeTakenSeats(eventId: String): Flow<Set<String>> = channelFlow {
        suspend fun load() = outcomeOf { server.takenSeats(eventId).getOrThrow().seatIds.toSet() }
        send(load().getOrThrow())

        // Several reasons to ask at once need one answer.
        val reasons = Channel<Unit>(Channel.CONFLATED)
        launch {
            retryingForever { works ->
                server.listenForSeats(eventId) {
                    works()
                    reasons.send(Unit)
                }
            }
        }
        launch { outdatedSeats.filter { it == eventId }.collect { reasons.send(Unit) } }
        launch {
            while (true) {
                delay(WATCH_AGAIN_AFTER)
                reasons.send(Unit)
            }
        }
        // One that fails is made up for when the connection is back.
        for (reason in reasons) load().onSuccess { send(it) }
    }.distinctUntilChanged()

    override fun observeOrders(): Flow<List<TicketOrder>> = flow {
        val isKnown = dao.hasOrders()
        if (!isKnown) refresh().getOrThrow()
        // What is known shows at once, and the server's answer replaces it.
        emitAll(merge(observeKnownOrders(), flow { if (isKnown) refresh() }))
    }

    override fun observeKnownOrders(): Flow<List<TicketOrder>> =
        combine(dao.observeOrders(), observeKnownCities()) { orders, cities ->
            val known = KnownCities(cities)
            orders.mapNotNull { it.toDomain(known) }
        }.distinctUntilChanged()

    override fun observeHold(): Flow<TicketOrder?> = combine(held, observeKnownCities()) { held, cities ->
        held?.let { (order, payUntil) ->
            OrderWithTickets(order.toEntity(), order.ticketEntities()).toDomain(KnownCities(cities))
                ?.copy(payUntil = payUntil)
        }
    }.distinctUntilChanged()

    override suspend fun refresh(): Outcome<Unit> = ordering.withLock { loadOrders() }

    override suspend fun hold(id: OrderId, eventId: String, seatIds: Set<String>): Outcome<Unit> =
        ordering.withLock {
            val outcome = outcomeOf {
                held.value = server.hold(id.value, HoldRequest(eventId, seatIds.toList())).getOrThrow().toHeld()
            }
            if (outcome.hasFailedWith(TicketsErrorCodes.SEATS_TAKEN)) outdatedSeats.tryEmit(eventId)
            outcome
        }

    override suspend fun giveUp(id: OrderId): Outcome<Unit> = ordering.withLock {
        val outcome = server.giveUp(id.value).onSuccess { forgetHeld(id) }
        if (outcome.hasFailedWith(TicketsErrorCodes.ALREADY_PAID)) loadOrders()
        outcome
    }

    /** When only loading it fails the order is still paid, and the server's signal brings it later. */
    override suspend fun pay(id: OrderId, cardId: String): Outcome<Unit> = ordering.withLock {
        val outcome = server.pay(id.value, cardId)
        val isOver = outcome is Outcome.Success || outcome.hasFailedWith(TicketsErrorCodes.HOLD_OVER)
        if (isOver) {
            loadOrders()
            forgetHeld(id)
        }
        outcome
    }

    override suspend fun refund(id: OrderId): Outcome<Unit> = ordering.withLock {
        server.refund(id.value).onSuccess { loadOrders() }
    }

    private suspend fun loadOrders(): Outcome<Unit> = outcomeOf {
        val userId = currentUser.id.first() ?: return@outcomeOf
        val (waiting, bought) = server.orders().getOrThrow().orders.partition { it.status == OrderStatuses.HELD }
        saveFor(userId) {
            dao.deleteOrders()
            dao.saveOrders(bought.map { it.toEntity() })
            dao.saveTickets(bought.flatMap { it.ticketEntities() })
            held.value = waiting.firstOrNull()?.toHeld()
        }
    }

    private suspend fun refreshCities(): Outcome<Unit> = outcomeOf {
        val userId = currentUser.id.first() ?: return@outcomeOf
        val cities = server.cities().getOrThrow().cities.map { it.toEntity() }
        saveFor(userId) {
            dao.deleteCities()
            dao.saveCities(cities)
        }
    }

    /** Not after a sign-out: nothing of the user's session stays on the device (ADR-034). */
    private suspend fun saveFor(userId: String, save: suspend () -> Unit) = transactions.write {
        if (currentUser.id.first() == userId) save()
    }

    private fun forgetHeld(id: OrderId) = held.update { held -> held?.takeIf { it.order.id != id.value } }

    private fun OrderResponse.toHeld() = HeldOrder(this, payUntil = now() + (secondsLeft ?: 0).seconds)

    private data class HeldOrder(val order: OrderResponse, val payUntil: Instant)

    private companion object {
        /** A little before the server forgets who is looking. */
        val WATCH_AGAIN_AFTER = (TicketsRules.WATCHING_MINUTES - 1).minutes
    }
}

private fun Outcome<Unit>.hasFailedWith(code: String): Boolean = this is Outcome.Failure && error.code == code
