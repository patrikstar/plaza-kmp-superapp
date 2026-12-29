package io.github.patrikstar.plaza.server.split

import io.github.patrikstar.plaza.feature.split.contract.SplitApi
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

internal fun Route.splitRoutes(split: SplitService) {
    authenticate(ACCESS_TOKEN) {
        get<SplitApi.Groups> { call.respond(split.groups(call.signedInUser().id)) }
        put<SplitApi.Group> {
            split.createGroup(call.signedInUser().id, it.id, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        get<SplitApi.Group.Changes> {
            call.respond(split.changes(call.signedInUser().id, it.parent.id, it.after))
        }
        put<SplitApi.Group.Member> {
            split.addMember(call.signedInUser().id, it.parent.id, it.memberId, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        delete<SplitApi.Group.Member> {
            split.removeMember(call.signedInUser().id, it.parent.id, it.memberId, it.shares)
            call.respond(HttpStatusCode.NoContent)
        }
        put<SplitApi.Group.Expense> {
            split.putExpense(call.signedInUser().id, it.parent.id, it.expenseId, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        delete<SplitApi.Group.Expense> {
            split.deleteExpense(call.signedInUser().id, it.parent.id, it.expenseId)
            call.respond(HttpStatusCode.NoContent)
        }
        put<SplitApi.Group.Settlement> {
            split.addSettlement(call.signedInUser().id, it.parent.id, it.settlementId, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        delete<SplitApi.Group.Settlement> {
            split.deleteSettlement(call.signedInUser().id, it.parent.id, it.settlementId)
            call.respond(HttpStatusCode.NoContent)
        }
    }
}
