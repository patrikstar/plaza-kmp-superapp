package io.github.patrikstar.plaza.feature.tickets.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.network.LiveConnection
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.core.network.listenFor
import io.github.patrikstar.plaza.core.network.networkCall
import io.github.patrikstar.plaza.feature.tickets.contract.CitiesResponse
import io.github.patrikstar.plaza.feature.tickets.contract.FilmsResponse
import io.github.patrikstar.plaza.feature.tickets.contract.HoldRequest
import io.github.patrikstar.plaza.feature.tickets.contract.OrderResponse
import io.github.patrikstar.plaza.feature.tickets.contract.OrdersResponse
import io.github.patrikstar.plaza.feature.tickets.contract.PayRequest
import io.github.patrikstar.plaza.feature.tickets.contract.PlanResponse
import io.github.patrikstar.plaza.feature.tickets.contract.ShowingsResponse
import io.github.patrikstar.plaza.feature.tickets.contract.TakenSeatsResponse
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsApi
import io.github.patrikstar.plaza.feature.tickets.contract.TicketsSignal
import io.github.patrikstar.plaza.feature.tickets.contract.TrainsResponse
import io.ktor.client.call.body
import io.ktor.client.plugins.resources.delete
import io.ktor.client.plugins.resources.get
import io.ktor.client.plugins.resources.put
import io.ktor.client.request.setBody

/** Tickets on the server (ADR-056), as the signed-in user. */
internal interface TicketsServer {
    suspend fun cities(): Outcome<CitiesResponse>

    suspend fun trains(from: String, to: String, day: String): Outcome<TrainsResponse>

    suspend fun films(): Outcome<FilmsResponse>

    suspend fun showings(filmId: String, day: String): Outcome<ShowingsResponse>

    suspend fun plan(id: String): Outcome<PlanResponse>

    /** From now on [listenForSeats] tells about this event, for a while. */
    suspend fun takenSeats(eventId: String): Outcome<TakenSeatsResponse>

    suspend fun orders(): Outcome<OrdersResponse>

    suspend fun hold(id: String, request: HoldRequest): Outcome<OrderResponse>

    suspend fun giveUp(id: String): Outcome<Unit>

    suspend fun pay(id: String, cardId: String): Outcome<Unit>

    suspend fun refund(id: String): Outcome<Unit>

    /**
     * Calls [onChange] whenever one of my orders may have changed, first of all when the connection opens. Throws when it
     * can't be opened, or is lost.
     */
    suspend fun listen(onChange: suspend () -> Unit)

    /** The same for the seats of an event. */
    suspend fun listenForSeats(eventId: String, onChange: suspend () -> Unit)
}

internal class KtorTicketsServer(
    private val client: ServerClient,
    private val live: LiveConnection,
) : TicketsServer {
    private val http get() = client.http

    override suspend fun cities(): Outcome<CitiesResponse> = networkCall { http.get(TicketsApi.Cities()).body() }

    override suspend fun trains(from: String, to: String, day: String): Outcome<TrainsResponse> =
        networkCall { http.get(TicketsApi.Trains(from, to, day)).body() }

    override suspend fun films(): Outcome<FilmsResponse> = networkCall { http.get(TicketsApi.Films()).body() }

    override suspend fun showings(filmId: String, day: String): Outcome<ShowingsResponse> =
        networkCall { http.get(TicketsApi.Showings(filmId, day)).body() }

    override suspend fun plan(id: String): Outcome<PlanResponse> =
        networkCall { http.get(TicketsApi.Plan(id)).body() }

    override suspend fun takenSeats(eventId: String): Outcome<TakenSeatsResponse> =
        networkCall { http.get(TicketsApi.TakenSeats(eventId)).body() }

    override suspend fun orders(): Outcome<OrdersResponse> = networkCall { http.get(TicketsApi.Orders()).body() }

    override suspend fun hold(id: String, request: HoldRequest): Outcome<OrderResponse> =
        networkCall { http.put(TicketsApi.Order(id)) { setBody(request) }.body() }

    override suspend fun giveUp(id: String): Outcome<Unit> = networkCall { http.delete(TicketsApi.Order(id)) }

    override suspend fun pay(id: String, cardId: String): Outcome<Unit> = networkCall {
        http.put(TicketsApi.Order.Paid(TicketsApi.Order(id))) { setBody(PayRequest(cardId)) }
    }

    override suspend fun refund(id: String): Outcome<Unit> =
        networkCall { http.put(TicketsApi.Order.Refunded(TicketsApi.Order(id))) }

    override suspend fun listen(onChange: suspend () -> Unit) = live.listenFor(TicketsSignal.CHANGED, onChange)

    override suspend fun listenForSeats(eventId: String, onChange: suspend () -> Unit) =
        live.listenFor(TicketsSignal.seatsChanged(eventId), onChange)
}
