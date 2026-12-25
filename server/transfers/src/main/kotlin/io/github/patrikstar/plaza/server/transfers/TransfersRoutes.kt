package io.github.patrikstar.plaza.server.transfers

import io.github.patrikstar.plaza.feature.transfers.contract.TransfersApi
import io.github.patrikstar.plaza.server.common.ACCESS_TOKEN
import io.github.patrikstar.plaza.server.common.signedInUser
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.plugins.ratelimit.RateLimitConfig
import io.ktor.server.plugins.ratelimit.RateLimitName
import io.ktor.server.plugins.ratelimit.rateLimit
import io.ktor.server.request.receive
import io.ktor.server.resources.get
import io.ktor.server.resources.post
import io.ktor.server.resources.put
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import kotlin.time.Duration.Companion.minutes

internal fun Route.transfersRoutes(
    transfers: TransfersService,
    payments: PaymentsService,
    requests: MoneyRequestsService,
) {
    authenticate(ACCESS_TOKEN) {
        get<TransfersApi.Changes> { call.respond(transfers.changes(call.signedInUser().id, it.after)) }
        get<TransfersApi.Rate> { call.respond(transfers.rate(it.from, it.to)) }
        get<TransfersApi.Person> { call.respond(transfers.person(it.id)) }
        put<TransfersApi.Own> {
            transfers.transfer(call.signedInUser().id, it.id, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        put<TransfersApi.Payment> {
            payments.pay(call.signedInUser().id, it.id, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        rateLimit(CODE_LIMIT) {
            post<TransfersApi.Payment.Code> {
                call.respond(payments.requestCode(call.signedInUser().id, it.parent.id, call.receive()))
            }
        }
        put<TransfersApi.Request> {
            requests.ask(call.signedInUser().id, it.id, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        put<TransfersApi.Request.Declined> {
            requests.decline(call.signedInUser().id, it.parent.id)
            call.respond(HttpStatusCode.NoContent)
        }
        put<TransfersApi.Request.Cancelled> {
            requests.cancel(call.signedInUser().id, it.parent.id)
            call.respond(HttpStatusCode.NoContent)
        }
    }
}

/** Every code is an email, and a new one brings new tries to guess it. */
fun RateLimitConfig.transfersLimit() {
    register(CODE_LIMIT) {
        rateLimiter(limit = CODES_PER_PERIOD, refillPeriod = PERIOD)
        requestKey { call -> call.signedInUser().id }
    }
}

private val CODE_LIMIT = RateLimitName("transfers-payment-code")
private const val CODES_PER_PERIOD = 10
private val PERIOD = 10.minutes
