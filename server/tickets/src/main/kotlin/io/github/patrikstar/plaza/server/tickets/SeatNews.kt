package io.github.patrikstar.plaza.server.tickets

import io.github.patrikstar.plaza.feature.tickets.contract.TicketsRules
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsSignal
import io.github.patrikstar.plaza.server.common.LiveConnections
import java.time.Clock
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.minutes

/**
 * Who is looking at the seats of an event, and hears when they change (ADR-056). In this process's memory, like the
 * [LiveConnections] themselves: a second server would have to pass the news on.
 */
internal class SeatNews(private val live: LiveConnections, private val clock: Clock) {
    /** Until when each person is told, by event. */
    private val watchers = ConcurrentHashMap<UUID, Map<UUID, Long>>()
    private val changed = ConcurrentHashMap.newKeySet<UUID>()

    fun watch(eventId: UUID, userId: UUID) {
        val until = clock.millis() + WATCHING.inWholeMilliseconds
        watchers.merge(eventId, mapOf(userId to until)) { old, new -> old + new }
    }

    /** Events somebody looks at now. */
    fun watched(): Set<UUID> {
        val now = clock.millis()
        watchers.keys.forEach { eventId ->
            watchers.computeIfPresent(eventId) { _, people -> people.filterValues { it > now }.ifEmpty { null } }
        }
        return watchers.keys.toSet()
    }

    /** After the transaction: whoever asks must find the change. */
    fun seatsChanged(eventId: UUID) {
        changed += eventId
    }

    /** Several changes since the last call are one signal. */
    fun tell() {
        val watched = watched()
        changed.toList().forEach { eventId ->
            // Before the signal: a change that comes now is told about next time.
            changed -= eventId
            if (eventId in watched) {
                val signal = TicketsSignal.seatsChanged(eventId.toString())
                watchers[eventId].orEmpty().keys.forEach { live.send(it, signal) }
            }
        }
    }

    private companion object {
        val WATCHING = TicketsRules.WATCHING_MINUTES.minutes
    }
}
