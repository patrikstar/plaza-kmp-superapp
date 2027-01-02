package io.github.patrikstar.plaza.server.tickets

import io.github.patrikstar.plaza.feature.tickets.contract.PlanResponse
import io.github.patrikstar.plaza.feature.tickets.contract.TakenSeatsResponse
import io.github.patrikstar.plaza.server.common.notFound
import io.github.patrikstar.plaza.server.common.uuid
import java.util.UUID

/** Where the seats of any event are, and which are taken. */
internal class SeatsService(private val store: TicketsStore, private val news: SeatNews) {

    fun plan(id: String): PlanResponse = (Plans.find(id) ?: throw notFound("This plan")).drawing

    suspend fun takenSeats(userId: UUID, eventId: String): TakenSeatsResponse {
        val id = uuid(eventId)
        if (store.transaction { event(id) } == null) throw notFound("This event")
        // Before reading: a change in between is told about, and not missed.
        news.watch(id, userId)
        return TakenSeatsResponse(store.transaction { takenSeats(id) })
    }
}
