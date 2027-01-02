package io.github.patrikstar.plaza.server.tickets

import io.github.patrikstar.plaza.server.common.Ledger
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopping
import io.ktor.server.routing.routing
import java.time.Clock
import kotlin.random.Random
import kotlin.time.Duration
import kotlinx.coroutines.launch
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.ktor.ext.get
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

/** @property stepTime how often a simulated passenger takes a seat, or gives one back, while somebody looks. */
class TicketsConfig(val stepTime: Duration) {
    init {
        require(stepTime.isPositive()) { "Passengers can't move every $stepTime" }
    }
}

/**
 * Needs a [Database], [LiveConnections] and a [TicketsConfig] from the assembler, a [Clock] from `server:auth` and the
 * [Ledger] from `server:accounts`.
 */
val ticketsModule: Module = module {
    single<TicketsStore> { create(::ticketsStore) }
    single<SeatNews>()
    single<SimulatedPassengers> { create(::simulatedPassengers) }
    single<EventSales>()
    single<TrainsService>()
    single<FilmsService>()
    single<SeatsService>()
    single<OrdersService>()
}

/** The routes of tickets, the end of holds, the passengers, and the news about seats. */
fun Application.ticketsFeature() {
    val store = get<TicketsStore>()
    val news = get<SeatNews>()
    val passengers = get<SimulatedPassengers>()
    val trains = get<TrainsService>()
    val films = get<FilmsService>()
    val seats = get<SeatsService>()
    val orders = get<OrdersService>()
    val config = get<TicketsConfig>()
    val clock = get<Clock>()
    routing { ticketsRoutes(trains, films, seats, orders) }
    val work = launch {
        launch { endHoldsOver(orders) }
        launch { movePassengers(passengers, news, config) }
        launch { tellSeatNews(news) }
        launch { deleteUnusedEvents(store, clock) }
    }
    // Before Koin closes the database.
    monitor.subscribe(ApplicationStopping) { work.cancel() }
}

private fun ticketsStore(database: Database) = TicketsStore(database)

private fun simulatedPassengers(store: TicketsStore, news: SeatNews, clock: Clock) =
    SimulatedPassengers(store, news, clock, Random.Default)
