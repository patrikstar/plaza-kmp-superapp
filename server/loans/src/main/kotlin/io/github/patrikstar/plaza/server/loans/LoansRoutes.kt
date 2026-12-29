package io.github.patrikstar.plaza.server.loans

import io.github.patrikstar.plaza.feature.loans.contract.LoansApi
import io.github.patrikstar.plaza.server.common.ACCESS_TOKEN
import io.github.patrikstar.plaza.server.common.signedInUser
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.resources.get
import io.ktor.server.resources.put
import io.ktor.server.response.respond
import io.ktor.server.routing.Route

internal fun Route.loansRoutes(overview: LoansOverview, applications: LoanApplications, payments: LoanPayments) {
    authenticate(ACCESS_TOKEN) {
        get<LoansApi> { call.respond(overview.mine(call.signedInUser().id)) }
        get<LoansApi.Terms> { call.respond(overview.terms()) }
        put<LoansApi.Application> {
            applications.apply(call.signedInUser().id, it.id, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        put<LoansApi.OfferAccepted> {
            applications.acceptOffer(call.signedInUser().id, it.id)
            call.respond(HttpStatusCode.NoContent)
        }
        put<LoansApi.OfferDeclined> {
            applications.declineOffer(call.signedInUser().id, it.id)
            call.respond(HttpStatusCode.NoContent)
        }
        put<LoansApi.DuePaid> {
            payments.payDueNow(call.signedInUser().id, it.id)
            call.respond(HttpStatusCode.NoContent)
        }
        put<LoansApi.Repaid> {
            payments.repay(call.signedInUser().id, it.id, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
    }
}
