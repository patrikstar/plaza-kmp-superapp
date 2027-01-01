package io.github.patrikstar.plaza.server.tickets

import io.github.patrikstar.plaza.server.common.repeatEvery
import io.github.patrikstar.plaza.server.common.tryNow
import java.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import org.slf4j.LoggerFactory

/** What is over is in the database: a restart loses nothing, and several servers can do this at once. */
internal suspend fun endHoldsOver(orders: OrdersService): Nothing =
    repeatEvery(HOLDS_PERIOD, logger, "Seats nobody paid for wait for the next try") { orders.endHoldsOver() }

/** Once in a while and not at every change: a popular train would send more signals than anybody can look at. */
internal suspend fun tellSeatNews(news: SeatNews): Nothing =
    repeatEvery(NEWS_PERIOD, logger, "The news about seats wait for the next try") { news.tell() }

/** Only where somebody is watching. */
internal suspend fun movePassengers(passengers: SimulatedPassengers, news: SeatNews, config: TicketsConfig): Nothing =
    repeatEvery(config.stepTime, logger, "Simulated passengers wait for the next try") {
        news.watched().forEach { eventId ->
            tryNow(logger, "The passengers of $eventId wait for the next try") { passengers.moveOne(eventId) }
        }
    }

/** Trains that somebody only looked at. */
internal suspend fun deleteUnusedEvents(store: TicketsStore, clock: Clock): Nothing =
    repeatEvery(CLEANING_PERIOD, logger, "Old events wait for the next try") {
        store.transaction { deleteUnusedEvents(clock.millis() - 1.days.inWholeMilliseconds) }
    }

private val HOLDS_PERIOD = 1.seconds
private val NEWS_PERIOD = 1.seconds
private val CLEANING_PERIOD = 1.hours
private val logger = LoggerFactory.getLogger("io.github.patrikstar.plaza.server.tickets.BackgroundWork")
