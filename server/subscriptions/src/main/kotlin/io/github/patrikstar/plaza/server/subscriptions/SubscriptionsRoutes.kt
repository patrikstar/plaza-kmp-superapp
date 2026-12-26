package io.github.patrikstar.plaza.server.subscriptions

import io.github.patrikstar.plaza.feature.subscriptions.contract.SubscriptionsApi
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

internal fun Route.subscriptionsRoutes(subscriptions: SubscriptionsService) {
    authenticate(ACCESS_TOKEN) {
        get<SubscriptionsApi> { call.respond(subscriptions.mine(call.signedInUser().id)) }
        get<SubscriptionsApi.Services> { call.respond(subscriptions.services()) }
        put<SubscriptionsApi.Subscription> {
            subscriptions.save(call.signedInUser().id, it.id, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        delete<SubscriptionsApi.Subscription> {
            subscriptions.remove(call.signedInUser().id, it.id)
            call.respond(HttpStatusCode.NoContent)
        }
    }
}
