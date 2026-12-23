package io.github.patrikstar.plaza.server.banking

import io.github.patrikstar.plaza.feature.banking.contract.BankingApi
import io.github.patrikstar.plaza.feature.banking.contract.CardFrozenRequest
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

internal fun Route.bankingRoutes(bank: BankingService) {
    authenticate(ACCESS_TOKEN) {
        get<BankingApi.Changes> { call.respond(bank.changes(call.signedInUser().id, it.after)) }
        get<BankingApi.Rate> { call.respond(bank.rate(it.from, it.to)) }
        put<BankingApi.Account> {
            bank.openAccount(call.signedInUser().id, it.id, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        put<BankingApi.AccountClosed> {
            bank.closeAccount(call.signedInUser().id, it.id)
            call.respond(HttpStatusCode.NoContent)
        }
        put<BankingApi.Card> {
            bank.issueCard(call.signedInUser().id, it.id, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        put<BankingApi.CardFrozen> {
            bank.setCardFrozen(call.signedInUser().id, it.id, call.receive<CardFrozenRequest>().isFrozen)
            call.respond(HttpStatusCode.NoContent)
        }
        put<BankingApi.Transfer> {
            bank.transfer(call.signedInUser().id, it.id, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        put<BankingApi.Payment> {
            bank.pay(call.signedInUser().id, it.id, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        rateLimit(CODE_LIMIT) {
            post<BankingApi.Payment.Code> {
                call.respond(bank.requestCode(call.signedInUser().id, it.parent.id, call.receive()))
            }
        }
    }
}

/** Every code is an email, and a new one brings new tries to guess it. */
fun RateLimitConfig.bankingLimit() {
    register(CODE_LIMIT) {
        rateLimiter(limit = CODES_PER_PERIOD, refillPeriod = PERIOD)
        requestKey { call -> call.signedInUser().id }
    }
}

private val CODE_LIMIT = RateLimitName("banking-payment-code")
private const val CODES_PER_PERIOD = 10
private val PERIOD = 10.minutes
