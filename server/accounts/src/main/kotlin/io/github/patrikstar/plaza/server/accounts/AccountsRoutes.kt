package io.github.patrikstar.plaza.server.accounts

import io.github.patrikstar.plaza.feature.accounts.contract.AccountsApi
import io.github.patrikstar.plaza.feature.accounts.contract.CardFrozenRequest
import io.github.patrikstar.plaza.server.common.ACCESS_TOKEN
import io.github.patrikstar.plaza.server.common.signedInUser
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.resources.get
import io.ktor.server.resources.put
import io.ktor.server.response.respond
import io.ktor.server.routing.Route

internal fun Route.accountsRoutes(accounts: AccountsService) {
    authenticate(ACCESS_TOKEN) {
        get<AccountsApi.Changes> { call.respond(accounts.changes(call.signedInUser().id, it.after)) }
        get<AccountsApi.SavingsRates> { call.respond(accounts.savingsRates()) }
        put<AccountsApi.Account> {
            accounts.openAccount(call.signedInUser().id, it.id, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        put<AccountsApi.AccountClosed> {
            accounts.closeAccount(call.signedInUser().id, it.id)
            call.respond(HttpStatusCode.NoContent)
        }
        put<AccountsApi.Card> {
            accounts.issueCard(call.signedInUser().id, it.id, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        put<AccountsApi.CardClosed> {
            accounts.closeCard(call.signedInUser().id, it.id)
            call.respond(HttpStatusCode.NoContent)
        }
        put<AccountsApi.CardFrozen> {
            accounts.setCardFrozen(call.signedInUser().id, it.id, call.receive<CardFrozenRequest>().isFrozen)
            call.respond(HttpStatusCode.NoContent)
        }
    }
}
