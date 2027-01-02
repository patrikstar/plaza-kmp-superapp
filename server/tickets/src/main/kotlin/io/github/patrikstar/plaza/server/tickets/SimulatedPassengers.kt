package io.github.patrikstar.plaza.server.tickets

import java.time.Clock
import java.util.UUID
import kotlin.random.Random

/** Other people on the train or in the cinema, who only pretend (ADR-056). They never touch a seat of a real order. */
internal class SimulatedPassengers(
    private val store: TicketsStore,
    private val news: SeatNews,
    private val clock: Clock,
    private val random: Random,
) {
    /** Those who bought before anybody looked. */
    fun of(plan: Plan): List<String> {
        val share = random.nextDouble(FIRST_SHARE.start, FIRST_SHARE.endInclusive)
        return plan.seats.keys.shuffled(random).take((plan.seats.size * share).toInt())
    }

    /** One of them buys a seat or gives one back. */
    suspend fun moveOne(eventId: UUID) {
        val hasMoved = store.transaction {
            lockEvents(setOf(eventId))
            val event = event(eventId)?.takeIf { it.startsAt > clock.millis() } ?: return@transaction false
            val seats = Plans.get(event.planId).seats.keys
            val taken = takenSeats(eventId).toSet()
            val simulated = simulatedSeats(eventId)
            val hasRoom = taken.size < seats.size * FULLEST
            when {
                hasRoom && random.nextDouble() < BUYS -> {
                    val seat = (seats - taken).random(random)
                    takeSeat(eventId, seat, orderId = null)
                }
                simulated.isNotEmpty() -> {
                    freeSimulatedSeat(eventId, simulated.random(random))
                    true
                }
                else -> false
            }
        }
        if (hasMoved) news.seatsChanged(eventId)
    }

    private companion object {
        val FIRST_SHARE = 0.2..0.7

        /** There is always something left to buy. */
        const val FULLEST = 0.85

        /** How often it is a purchase: a train fills up rather than empties. */
        const val BUYS = 0.75
    }
}
