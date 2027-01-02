package io.github.patrikstar.plaza.server.tickets

import io.github.patrikstar.plaza.feature.tickets.contract.TicketsApi
import io.github.patrikstar.plaza.server.common.ACCESS_TOKEN
import io.github.patrikstar.plaza.server.common.signedInUser
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.resources.delete
import io.ktor.server.resources.get
import io.ktor.server.resources.put
import io.ktor.server.response.respond
import io.ktor.server.routing.Route

internal fun Route.ticketsRoutes(
    trains: TrainsService,
    films: FilmsService,
    seats: SeatsService,
    orders: OrdersService,
) {
    authenticate(ACCESS_TOKEN) {
        get<TicketsApi.Cities> { call.respond(trains.cities()) }
        get<TicketsApi.Trains> { call.respond(trains.trains(it.from, it.to, it.day)) }
        get<TicketsApi.Films> { call.respond(films.films()) }
        get<TicketsApi.Showings> { call.respond(films.showings(it.id, it.day)) }
        get<TicketsApi.Plan> { call.respond(seats.plan(it.id)) }
        get<TicketsApi.TakenSeats> { call.respond(seats.takenSeats(call.signedInUser().id, it.id)) }
        get<TicketsApi.Orders> { call.respond(orders.mine(call.signedInUser().id)) }
        put<TicketsApi.Order> { call.respond(orders.hold(call.signedInUser().id, it.id, call.receive())) }
        delete<TicketsApi.Order> {
            orders.giveUp(call.signedInUser().id, it.id)
            call.respond(HttpStatusCode.NoContent)
        }
        put<TicketsApi.Order.Paid> {
            orders.pay(call.signedInUser().id, it.parent.id, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        put<TicketsApi.Order.Refunded> {
            orders.refund(call.signedInUser().id, it.parent.id)
            call.respond(HttpStatusCode.NoContent)
        }
    }
}
